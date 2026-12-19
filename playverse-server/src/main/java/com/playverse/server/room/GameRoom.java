package com.playverse.server.room;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.model.Difficulty;
import com.playverse.shared.model.GameType;
import com.playverse.shared.protocol.MessageType;
import com.playverse.shared.protocol.Protocol;
import com.playverse.server.config.ArenaProperties;
import com.playverse.server.config.NamedThreadFactory;
import com.playverse.games.common.AiTurnState;
import com.playverse.games.common.GameEvent;
import com.playverse.games.common.GameRound;
import com.playverse.games.common.IllegalMoveException;
import com.playverse.games.common.Match;
import com.playverse.games.common.Move;
import com.playverse.games.common.MoveParser;
import com.playverse.games.common.PhysicsRound;
import com.playverse.games.common.RoundOutcome;
import com.playverse.games.dotsboxes.DotsAndBoxesRound;
import com.playverse.games.penfight.AbstractPhysicsRound;
import com.playverse.games.penfight.DeskDuelRound;
import com.playverse.server.net.ClientSession;
import com.playverse.server.net.Messages;
import com.playverse.server.persistence.MatchHistoryService;
import com.playverse.server.persistence.MatchSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * A room where one group plays. Each room is an <b>actor</b>: it owns one single-threaded
 * scheduled executor (its "game loop", thread name {@code room-ABCDE}) and every change to the
 * room's state happens on that thread.
 *
 * <p>Network threads (TCP readers, WebSocket handlers) never touch the state directly; they call
 * the public methods below, which only post a task to the loop. That gives us:
 * <ul>
 *   <li>no locks around game state, and no race between two players moving at once;</li>
 *   <li>turn timers and the physics tick scheduled on the same thread as the moves they affect;</li>
 *   <li>bots thinking on the shared AI pool, with the chosen move posted back to the loop.</li>
 * </ul>
 */
public class GameRoom {

    private static final Logger log = LoggerFactory.getLogger(GameRoom.class);

    public static final int MAX_SEATS = 6;
    private static final long PHYSICS_TICK_MS = 16;
    private static final double PHYSICS_DT = 1.0 / 60.0;
    private static final long CHAT_COOLDOWN_MS = 400;

    private final String code;
    private final ScheduledThreadPoolExecutor loop;
    private final Executor aiExecutor;
    private final MatchHistoryService history;
    private final ArenaProperties.Game rules;
    private final Consumer<GameRoom> onClose;
    private final Random random = new Random();

    // ---------- state owned by the game-loop thread ----------
    private final Map<String, RoomPlayer> players = new LinkedHashMap<>();
    private final RoomSettings settings;
    private RoomStatus status = RoomStatus.LOBBY;
    private String hostId;
    private Match match;
    private int turnSeq;
    private long turnEndsAt;
    private ScheduledFuture<?> turnTimer;
    private ScheduledFuture<?> physicsTicker;
    private ScheduledFuture<?> roundBreak;
    private int frameCount;
    private int botCounter;
    private boolean closed;
    private boolean paused;
    private long pausedRemainingMs;

    // ---------- published for other threads ----------
    private volatile RoomSummary summary;
    private volatile long lastActivity = System.currentTimeMillis();

    public GameRoom(String code, RoomSettings settings, Executor aiExecutor, MatchHistoryService history,
                    ArenaProperties.Game rules, Consumer<GameRoom> onClose) {
        this.code = code;
        this.settings = settings;
        this.aiExecutor = aiExecutor;
        this.history = history;
        this.rules = rules;
        this.onClose = onClose;
        this.loop = new ScheduledThreadPoolExecutor(1, new NamedThreadFactory("room-" + code + "-", true));
        this.loop.setRemoveOnCancelPolicy(true);
        publishSummary();
    }

    // =====================================================================
    // Public API: safe to call from any thread. Each call becomes a task on the loop.
    // =====================================================================

    public String code() {
        return code;
    }

    public RoomSummary summary() {
        return summary;
    }

    public long lastActivity() {
        return lastActivity;
    }

    /** Called once by the RoomManager right after the room is created. */
    public void open(ClientSession host, int bots, boolean startNow) {
        execute(() -> {
            if (!addHuman(host)) {
                return;
            }
            hostId = host.id();
            for (int i = 0; i < bots; i++) {
                addBotSeat();
            }
            broadcastRoom();
            if (startNow) {
                startMatch(host.id());
            }
        });
    }

    public void join(ClientSession session) {
        execute(() -> {
            if (status != RoomStatus.LOBBY) {
                session.send(Messages.error("IN_PROGRESS", "That room is already playing. Try another code."));
                return;
            }
            if (addHuman(session)) {
                systemChat(session.name() + " joined");
                broadcastRoom();
            }
        });
    }

    public void leave(ClientSession session) {
        execute(() -> removeHuman(session, session.name() + " left"));
    }

    public void disconnected(ClientSession session) {
        execute(() -> removeHuman(session, session.name() + " lost connection"));
    }

    public void changeSettings(ClientSession session, JsonNode msg) {
        execute(() -> {
            if (!requireHost(session) || !requireStatus(session, RoomStatus.LOBBY)) {
                return;
            }
            try {
                if (msg.hasNonNull("game")) settings.game(GameType.parse(msg.get("game").asText()));
                if (msg.hasNonNull("difficulty")) {
                    settings.difficulty(Difficulty.parse(msg.get("difficulty").asText(), settings.difficulty()));
                }
                if (msg.hasNonNull("rounds")) settings.rounds(msg.get("rounds").asInt(3));
                if (msg.hasNonNull("isPublic")) settings.isPublic(msg.get("isPublic").asBoolean());
            } catch (IllegalArgumentException e) {
                session.send(Messages.error("BAD_SETTINGS", "That game doesn't exist"));
                return;
            }
            broadcastRoom();
        });
    }

    public void addBot(ClientSession session) {
        execute(() -> {
            if (!requireHost(session) || !requireStatus(session, RoomStatus.LOBBY)) {
                return;
            }
            if (players.size() >= MAX_SEATS) {
                session.send(Messages.error("ROOM_FULL", "A room holds at most " + MAX_SEATS + " players"));
                return;
            }
            addBotSeat();
            broadcastRoom();
        });
    }

    public void removePlayer(ClientSession session, String playerId) {
        execute(() -> {
            if (!requireHost(session) || !requireStatus(session, RoomStatus.LOBBY)) {
                return;
            }
            RoomPlayer target = players.get(playerId);
            if (target == null || target.id().equals(hostId)) {
                return;
            }
            players.remove(playerId);
            if (target.session() != null) {
                clearRoomCode(target.session());
                target.send(leftRoomMessage());
                target.send(Messages.event("removed", "The host removed you from the room", null));
                systemChat(target.name() + " was removed");
            }
            broadcastRoom();
        });
    }

    public void start(ClientSession session) {
        execute(() -> {
            if (requireHost(session) && requireStatus(session, RoomStatus.LOBBY)) {
                startMatch(session.id());
            }
        });
    }

    public void rematch(ClientSession session) {
        execute(() -> {
            if (requireHost(session) && requireStatus(session, RoomStatus.FINISHED)) {
                dropReplacedPlayers();
                startMatch(session.id());
            }
        });
    }

    public void backToLobby(ClientSession session) {
        execute(() -> {
            if (requireHost(session) && requireStatus(session, RoomStatus.FINISHED)) {
                dropReplacedPlayers();
                status = RoomStatus.LOBBY;
                match = null;
                broadcastRoom();
            }
        });
    }

    public void move(ClientSession session, JsonNode moveJson) {
        execute(() -> {
            if (!requirePlaying(session)) return;
            try {
                if (match.type().isPhysics()) {
                    throw new IllegalMoveException("In this game you flick your pen");
                }
                applyMove(session.id(), MoveParser.parseMove(match.type(), moveJson));
            } catch (IllegalMoveException e) {
                session.send(Messages.error("ILLEGAL_MOVE", e.getMessage()));
            }
        });
    }

    public void flick(ClientSession session, JsonNode msg) {
        execute(() -> {
            if (!requirePlaying(session)) return;
            try {
                if (!match.type().isPhysics()) {
                    throw new IllegalMoveException("This game doesn't use flicks");
                }
                applyMove(session.id(), MoveParser.parseFlick(msg));
            } catch (IllegalMoveException e) {
                session.send(Messages.error("ILLEGAL_MOVE", e.getMessage()));
            }
        });
    }

    public void pause(ClientSession session) {
        execute(() -> {
            if (!requirePlaying(session)) return;
            long humans = players.values().stream().filter(RoomPlayer::isConnectedHuman).count();
            if (humans > 1 || paused) return;
            paused = true;
            cancel(turnTimer);
            cancel(roundBreak);
            pausedRemainingMs = turnEndsAt > 0 ? Math.max(1000L, turnEndsAt - System.currentTimeMillis()) : 0;
            turnEndsAt = 0;
            broadcastState();
        });
    }

    public void resume(ClientSession session) {
        execute(() -> {
            if (!requirePlaying(session) || !paused) return;
            paused = false;
            GameRound round = match == null ? null : match.round();
            if (round != null && round.isOver()) {
                if (match.isFinished()) {
                    finishMatch();
                } else {
                    startRound();
                }
                return;
            }
            if (round != null && !(round instanceof PhysicsRound p && p.isMoving())) {
                String current = round.currentPlayer();
                RoomPlayer player = current == null ? null : players.get(current);
                int seq = ++turnSeq;
                if (player == null || player.isBotControlled()) {
                    turnEndsAt = 0;
                    turnTimer = scheduleForTurn(seq, 400L, () -> askBot(seq));
                } else {
                    long limitMs = pausedRemainingMs > 0 ? pausedRemainingMs
                            : (settings.timer() <= 0 ? 999_000L : settings.timer() * 1000L);
                    turnEndsAt = System.currentTimeMillis() + limitMs;
                    turnTimer = scheduleForTurn(seq, limitMs, () -> onTimeout(seq));
                }
            }
            pausedRemainingMs = 0;
            broadcastState();
        });
    }

    public void chat(ClientSession session, String rawText) {
        execute(() -> {
            RoomPlayer sender = players.get(session.id());
            if (sender == null) return;
            String text = rawText == null ? "" : rawText.replaceAll("\\p{Cntrl}", " ").strip();
            if (text.isEmpty()) return;
            if (text.length() > Protocol.MAX_CHAT_LENGTH) {
                text = text.substring(0, Protocol.MAX_CHAT_LENGTH);
            }
            long now = System.currentTimeMillis();
            if (now - session.lastChatAt() < CHAT_COOLDOWN_MS) {
                session.send(Messages.error("SLOW_DOWN", "You're sending messages too fast"));
                return;
            }
            session.lastChatAt(now);
            ObjectNode message = Messages.of(MessageType.CHAT_MESSAGE);
            message.put("from", sender.id());
            message.put("name", sender.name());
            message.put("color", sender.color());
            message.put("text", text);
            message.put("at", now);
            broadcast(message);
        });
    }

    /** Closes the room if nobody real is left or it has been idle too long. */
    public void sweep(long idleLimitMs) {
        execute(false, () -> {
            boolean nobodyHere = players.values().stream().noneMatch(RoomPlayer::isConnectedHuman);
            boolean idle = System.currentTimeMillis() - lastActivity > idleLimitMs;
            if (nobodyHere || idle) {
                if (idle) {
                    broadcast(Messages.event("closed", "The room closed after being idle", null));
                    players.values().forEach(p -> {
                        if (p.session() != null) {
                            clearRoomCode(p.session());
                            p.send(leftRoomMessage());
                        }
                    });
                }
                close();
            }
        });
    }

    /** Stops the game loop. Used on server shutdown. */
    public void shutdownNow() {
        closed = true;
        loop.shutdownNow();
    }

    // =====================================================================
    // Everything below runs on the game-loop thread only.
    // =====================================================================

    private void execute(Runnable task) {
        execute(true, task);
    }

    /** Posts a task to the game loop. {@code activity} = this came from a player, so the room isn't idle. */
    private void execute(boolean activity, Runnable task) {
        try {
            loop.execute(() -> {
                if (closed) return;
                try {
                    task.run();
                } catch (RuntimeException e) {
                    log.error("Room {} task failed", code, e);
                } finally {
                    if (activity) {
                        lastActivity = System.currentTimeMillis();
                    }
                    publishSummary();
                }
            });
        } catch (RejectedExecutionException e) {
            log.debug("Room {} is closed; dropped a task", code);
        }
    }

    /** Schedules a task on the loop that only runs if the turn hasn't moved on in the meantime. */
    private ScheduledFuture<?> scheduleForTurn(int seq, long delayMs, Runnable task) {
        return loop.schedule(() -> {
            if (closed || seq != turnSeq) return;
            try {
                task.run();
            } catch (RuntimeException e) {
                log.error("Room {} timed task failed", code, e);
            } finally {
                publishSummary();
            }
        }, delayMs, TimeUnit.MILLISECONDS);
    }

    // ---------------------------------------------------------------- seats

    private boolean addHuman(ClientSession session) {
        if (players.containsKey(session.id())) {
            return true;
        }
        if (players.size() >= MAX_SEATS) {
            session.send(Messages.error("ROOM_FULL", "That room is full"));
            return false;
        }
        // Two players with the same ink would be impossible to tell apart on the board.
        Set<String> taken = new HashSet<>();
        players.values().forEach(p -> taken.add(p.color().toUpperCase()));
        String color = taken.contains(session.color().toUpperCase()) ? BotRoster.pickColor(taken, random) : session.color();
        players.put(session.id(), RoomPlayer.human(session, color));
        session.roomCode(code);
        return true;
    }

    private void addBotSeat() {
        Set<String> names = new HashSet<>();
        Set<String> colors = new HashSet<>();
        players.values().forEach(p -> {
            names.add(p.name());
            colors.add(p.color().toUpperCase());
        });
        String id = "bot-" + code + "-" + (++botCounter);
        String botName = (botCounter == 1 && settings.opponentName() != null && !settings.opponentName().isBlank())
                ? settings.opponentName()
                : BotRoster.pickName(names, random);
        players.put(id, RoomPlayer.bot(id, botName, BotRoster.pickColor(colors, random)));
    }

    private void removeHuman(ClientSession session, String chatLine) {
        RoomPlayer player = players.get(session.id());
        if (player == null || player.session() == null) {
            return;
        }
        clearRoomCode(session);
        if (session.connection().isOpen()) {
            session.send(leftRoomMessage());
        }
        if (status == RoomStatus.PLAYING) {
            // Keep the seat so the match can finish; a bot plays it from now on.
            player.handOverToBot();
            systemChat(chatLine + ". A bot is playing for them.");
            GameRound round = match == null ? null : match.round();
            boolean moving = round instanceof PhysicsRound p && p.isMoving();
            if (round != null && !moving && player.id().equals(round.currentPlayer())) {
                scheduleTurn();
                broadcastState();
            }
        } else {
            players.remove(player.id());
            systemChat(chatLine);
        }
        if (players.values().stream().noneMatch(RoomPlayer::isConnectedHuman)) {
            close();
            return;
        }
        if (player.id().equals(hostId)) {
            hostId = players.values().stream().filter(RoomPlayer::isConnectedHuman)
                    .map(RoomPlayer::id).findFirst().orElse(null);
            RoomPlayer newHost = players.get(hostId);
            systemChat(newHost.name() + " is the host now");
        }
        broadcastRoom();
    }

    /** Carries the room code so a client that already moved to another room can ignore it. */
    private ObjectNode leftRoomMessage() {
        ObjectNode message = Messages.of(MessageType.LEFT_ROOM);
        message.put("code", code);
        return message;
    }

    private void dropReplacedPlayers() {
        players.values().removeIf(RoomPlayer::replacedByBot);
    }

    private void clearRoomCode(ClientSession session) {
        if (code.equals(session.roomCode())) {
            session.roomCode(null);
        }
    }

    // ---------------------------------------------------------------- match flow

    private void startMatch(String requestedBy) {
        GameType game = settings.game();
        int count = players.size();
        if (count < game.minPlayers() || count > game.maxPlayers()) {
            String need = game.minPlayers() == game.maxPlayers()
                    ? "exactly " + game.minPlayers()
                    : game.minPlayers() + " to " + game.maxPlayers();
            RoomPlayer host = players.get(requestedBy);
            if (host != null) {
                host.send(Messages.error("PLAYER_COUNT", game.displayName() + " needs " + need
                        + " players. This room has " + count + "."));
            }
            return;
        }
        Map<String, String> names = new LinkedHashMap<>();
        players.values().forEach(p -> names.put(p.id(), p.name()));
        Map<String, Object> props = new java.util.HashMap<>();
        props.put("mode", settings.mode());
        props.put("desk", settings.desk());
        props.put("teams", settings.teams());
        props.put("difficulty", settings.difficulty());
        props.put("timer", settings.timer());
        props.put("scenarioPolicy", settings.scenarioPolicy());
        props.put("autoScenario", settings.autoScenario());
        if (settings.scenarioSeed() != null) props.put("scenarioSeed", settings.scenarioSeed());
        if (settings.opponentName() != null) props.put("opponentName", settings.opponentName());
        if (settings.personality() != null) props.put("personality", settings.personality());
        match = new Match(game, new ArrayList<>(players.keySet()), names, settings.rounds(), random, props);
        status = RoomStatus.PLAYING;
        broadcastRoom();
        broadcast(Messages.event("start", game.displayName() + " is starting", null));
        startRound();
    }

    private void startRound() {
        GameRound round = match.startNextRound();
        turnSeq++;
        String label = match.type() == GameType.BULLSEYE ? "End " : "Round ";
        broadcast(Messages.event("round", label + match.roundNumber() + " of " + match.totalRounds(), null));
        log.debug("Room {} started round {} of {}", code, match.roundNumber(), match.type());
        if (round.isOver()) {
            afterTurn();
        } else {
            scheduleTurn();
            broadcastState();
        }
    }

    /** Arms the timer for whoever's turn it is, or asks a bot to think. */
    private void scheduleTurn() {
        cancel(turnTimer);
        GameRound round = match.round();
        String current = round.currentPlayer();
        if (current == null) return;
        int seq = ++turnSeq;
        int tSec = settings.timer();
        long limitMs;
        if (tSec <= 0) {
            limitMs = 999_000L;
        } else {
            limitMs = tSec * 1000L;
        }
        RoomPlayer player = players.get(current);
        if (player == null || player.isBotControlled()) {
            if (round instanceof AbstractPhysicsRound phys) {
                phys.setAiTurnState(AiTurnState.WAITING_FOR_TURN);
            }
            turnEndsAt = 0;
            long think = Math.min(limitMs / 2, rules.botThinkMinMs()
                    + random.nextInt(Math.max(1, rules.botThinkMaxMs() - rules.botThinkMinMs())));
            if (tSec <= 8 && tSec > 0) think = Math.min(think, 450L);
            turnTimer = scheduleForTurn(seq, think, () -> askBot(seq));
        } else {
            turnEndsAt = System.currentTimeMillis() + limitMs;
            turnTimer = scheduleForTurn(seq, limitMs, () -> onTimeout(seq));
        }
    }

    /** Runs the bot's search on the AI pool; the answer comes back to the loop thread. */
    private void askBot(int seq) {
        if (paused) return;
        GameRound liveRound = match.round();
        if (liveRound instanceof AbstractPhysicsRound phys) {
            phys.setAiTurnState(AiTurnState.ANALYZING);
        }
        GameRound snapshot = liveRound.copy();
        String botId = snapshot.currentPlayer();
        if (botId == null) return;
        Difficulty difficulty = players.get(botId).isHuman() ? Difficulty.NORMAL : settings.difficulty();
        long seed = random.nextLong();
        CompletableFuture
                .supplyAsync(() -> {
                    Move move = snapshot.chooseBotMove(difficulty, new Random(seed));
                    return new Object[]{move, snapshot instanceof AbstractPhysicsRound p ? p.lastAiDebug() : null};
                }, aiExecutor)
                .whenCompleteAsync((res, error) -> {
                    if (closed || paused || seq != turnSeq) return;
                    try {
                        if (error != null) {
                            log.warn("Bot in room {} failed to move", code, error);
                            onTimeout(seq);
                        } else {
                            Move move = (Move) res[0];
                            if (match != null && match.round() instanceof AbstractPhysicsRound livePhys) {
                                if (res[1] instanceof com.playverse.games.common.AiDecisionDebug dbg) {
                                    livePhys.recordAiDebug(dbg);
                                }
                                livePhys.setAiTurnState(AiTurnState.EXECUTING_SHOT);
                            }
                            applyMove(botId, move);
                        }
                    } catch (RuntimeException e) {
                        log.error("Room {} could not apply bot move", code, e);
                    } finally {
                        publishSummary();
                    }
                }, loop);
    }

    private void onTimeout(int seq) {
        if (paused || seq != turnSeq || match == null) return;
        GameRound round = match.round();
        if (round.isOver() || (round instanceof PhysicsRound p && p.isMoving())) return;
        turnSeq++;
        round.onTimeout();
        broadcastEvents(round);
        afterTurn();
    }

    private void applyMove(String playerId, Move move) {
        GameRound round = match.round();
        if (round instanceof PhysicsRound physics && physics.isMoving()) {
            throw new IllegalMoveException("Wait for the pens to stop");
        }
        round.apply(playerId, move);
        turnSeq++;
        cancel(turnTimer);
        broadcastEvents(round);
        if (round instanceof PhysicsRound physics && physics.isMoving()) {
            startPhysics(physics);
        } else {
            afterTurn();
        }
    }

    /** Steps the simulation 60 times a second and streams 30 frames a second to everyone. */
    private void startPhysics(PhysicsRound physics) {
        frameCount = 0;
        if (physics instanceof AbstractPhysicsRound phys) {
            phys.setAiTurnState(AiTurnState.WAITING_FOR_PHYSICS);
        }
        broadcastState();
        physicsTicker = loop.scheduleAtFixedRate(() -> {
            if (closed || paused) return;
            try {
                physics.step(PHYSICS_DT);
                frameCount++;
                boolean still = !physics.isMoving();
                if (frameCount % 2 == 0 || still) {
                    ObjectNode frame = Messages.of(MessageType.FRAME);
                    frame.put("t", System.currentTimeMillis());
                    frame.set("bodies", physics.frame());
                    ArrayNode hits = physics.hits();
                    if (!hits.isEmpty()) {
                        frame.set("hits", hits);
                    }
                    broadcast(frame);
                }
                if (still) {
                    if (physics instanceof AbstractPhysicsRound phys) {
                        phys.setAiTurnState(AiTurnState.TURN_COMPLETED);
                    }
                    cancel(physicsTicker);
                    broadcastEvents(physics);
                    afterTurn();
                    publishSummary();
                }
            } catch (RuntimeException e) {
                log.error("Physics tick failed in room {}", code, e);
                cancel(physicsTicker);
            }
        }, PHYSICS_TICK_MS, PHYSICS_TICK_MS, TimeUnit.MILLISECONDS);
    }

    private void afterTurn() {
        GameRound round = match.round();
        if (round.isOver()) {
            finishRound(round.outcome());
        } else {
            scheduleTurn();
            broadcastState();
        }
    }

    private void finishRound(RoundOutcome outcome) {
        cancel(turnTimer);
        turnEndsAt = 0;
        match.recordRound(outcome);
        broadcast(Messages.event("roundOver", outcome.summary(), outcome.winners().isEmpty() ? null : outcome.winners().get(0)));
        broadcastState();
        int seq = ++turnSeq;
        roundBreak = scheduleForTurn(seq, rules.roundBreakSeconds() * 1000L, () -> {
            if (match.isFinished()) {
                finishMatch();
            } else {
                startRound();
            }
        });
    }

    private void finishMatch() {
        status = RoomStatus.FINISHED;
        broadcastState();
        List<Match.Standing> standings = match.standings();
        List<String> winners = match.winners();

        ObjectNode over = Messages.of(MessageType.MATCH_OVER);
        over.put("game", match.type().name());
        over.put("championshipRound", settings.championshipRound());
        if (settings.championshipRunId() != null) {
            over.put("championshipRunId", settings.championshipRunId());
        }
        over.put("difficulty", settings.difficulty().name());
        if (match.lastOutcome() != null) {
            over.put("outcomeSummary", match.lastOutcome().summary());
        }
        if (match.round() instanceof DeskDuelRound dd) {
            ObjectNode nativeStats = over.putObject("nativeStats");
            ObjectNode ko = nativeStats.putObject("knockouts");
            dd.knockouts().forEach(ko::put);
            if (dd.scenario() != null) {
                nativeStats.put("scenarioTitle", dd.scenario().title());
                nativeStats.put("scenarioSeed", String.valueOf(dd.scenario().seed()));
                nativeStats.put("desk", dd.scenario().desk());
            }
        } else if (match.round() instanceof DotsAndBoxesRound db) {
            ObjectNode nativeStats = over.putObject("nativeStats");
            ObjectNode boxes = nativeStats.putObject("boxCounts");
            db.livePoints().forEach(boxes::put);
        }
        ArrayNode list = over.putArray("standings");
        for (Match.Standing s : standings) {
            ObjectNode row = list.addObject();
            row.put("playerId", s.playerId());
            row.put("name", s.name());
            row.put("wins", s.wins());
            row.put("points", s.points());
            row.put("place", s.place());
            RoomPlayer p = players.get(s.playerId());
            if (p != null) row.put("color", p.color());
        }
        ArrayNode winnerIds = over.putArray("winnerIds");
        winners.forEach(winnerIds::add);
        broadcast(over);
        broadcastRoom();

        List<MatchSummary.Participant> people = new ArrayList<>();
        for (Match.Standing s : standings) {
            RoomPlayer p = players.get(s.playerId());
            boolean bot = p == null || !p.isHuman();
            people.add(new MatchSummary.Participant(s.name(), bot, winners.contains(s.playerId())));
        }
        // Hand the immutable summary to the database thread; the game loop moves on immediately.
        history.record(new MatchSummary(match.type(), code, match.startedAt(), Instant.now(),
                match.roundNumber(), people));
    }

    // ---------------------------------------------------------------- messages

    private void broadcast(ObjectNode message) {
        for (RoomPlayer player : players.values()) {
            player.send(message);
        }
    }

    private void broadcastEvents(GameRound round) {
        for (GameEvent event : round.drainEvents()) {
            broadcast(Messages.event(event.kind(), event.text(), event.playerId()));
        }
    }

    private void systemChat(String text) {
        ObjectNode message = Messages.of(MessageType.CHAT_MESSAGE);
        message.put("system", true);
        message.put("text", text);
        message.put("at", System.currentTimeMillis());
        broadcast(message);
    }

    private void broadcastRoom() {
        ObjectNode message = Messages.of(MessageType.ROOM);
        ObjectNode room = message.putObject("room");
        room.put("code", code);
        room.put("hostId", hostId);
        room.put("status", status.name());
        ObjectNode s = room.putObject("settings");
        s.put("game", settings.game().name());
        s.put("difficulty", settings.difficulty().name());
        s.put("rounds", settings.rounds());
        s.put("isPublic", settings.isPublic());
        room.put("maxSeats", MAX_SEATS);
        ArrayNode list = room.putArray("players");
        players.values().forEach(p -> p.writeTo(list.addObject()));
        broadcast(message);
    }

    private void broadcastState() {
        if (match == null || match.round() == null) return;
        for (RoomPlayer player : players.values()) {
            if (player.session() != null) {
                player.send(stateFor(player.id()));
            }
        }
    }

    private ObjectNode stateFor(String viewerId) {
        GameRound round = match.round();
        ObjectNode message = Messages.of(MessageType.STATE);
        ObjectNode state = message.putObject("state");
        state.put("game", match.type().name());
        state.put("paused", paused);
        state.put("phase", phase(round));
        state.put("round", match.roundNumber());
        state.put("totalRounds", match.totalRounds());
        state.put("turnPlayerId", round.currentPlayer());
        state.put("turnEndsAt", turnEndsAt);
        state.put("serverTime", System.currentTimeMillis());
        state.put("you", viewerId);
        Map<String, Integer> live = round.livePoints();
        ArrayNode list = state.putArray("players");
        for (String id : match.seats()) {
            RoomPlayer p = players.get(id);
            ObjectNode node = list.addObject();
            if (p != null) {
                p.writeTo(node);
            } else {
                node.put("id", id);
            }
            node.put("wins", match.wins().get(id));
            node.put("points", match.points().get(id));
            node.put("roundPoints", live.getOrDefault(id, 0));
        }
        state.set("board", round.view(viewerId));
        RoundOutcome last = match.lastOutcome();
        if (last != null) {
            ObjectNode outcome = state.putObject("outcome");
            outcome.put("summary", last.summary());
            ArrayNode w = outcome.putArray("winners");
            last.winners().forEach(w::add);
        }
        return message;
    }

    private String phase(GameRound round) {
        if (status == RoomStatus.FINISHED) return "MATCH_OVER";
        if (round.isOver()) return "ROUND_OVER";
        if (round instanceof PhysicsRound p && p.isMoving()) return "MOVING";
        return "PLAYING";
    }

    // ---------------------------------------------------------------- guards & housekeeping

    private boolean requireHost(ClientSession session) {
        if (!session.id().equals(hostId)) {
            session.send(Messages.error("NOT_HOST", "Only the host can do that"));
            return false;
        }
        return true;
    }

    private boolean requireStatus(ClientSession session, RoomStatus expected) {
        if (status != expected) {
            session.send(Messages.error("WRONG_STATE", switch (expected) {
                case LOBBY -> "You can only do that in the lobby";
                case PLAYING -> "No match is running";
                case FINISHED -> "Finish the match first";
            }));
            return false;
        }
        return true;
    }

    private boolean requirePlaying(ClientSession session) {
        if (!players.containsKey(session.id())) {
            session.send(Messages.error("NOT_IN_ROOM", "Join a room first"));
            return false;
        }
        return requireStatus(session, RoomStatus.PLAYING) && match.round() != null;
    }

    private static void cancel(ScheduledFuture<?> future) {
        if (future != null) {
            future.cancel(false);
        }
    }

    private void close() {
        if (closed) return;
        closed = true;
        cancel(turnTimer);
        cancel(physicsTicker);
        cancel(roundBreak);
        loop.shutdown();
        onClose.accept(this);
        log.info("Room {} closed", code);
    }

    private void publishSummary() {
        int humans = (int) players.values().stream().filter(RoomPlayer::isConnectedHuman).count();
        RoomPlayer host = hostId == null ? null : players.get(hostId);
        summary = new RoomSummary(code, settings.game(), settings.game().displayName(), status,
                host == null ? "" : host.name(), players.size(), humans, MAX_SEATS, settings.isPublic(), lastActivity);
    }

    /** For the server monitor: is this room's loop thread busy right now? */
    public int queuedTasks() {
        return loop.getQueue().size();
    }
}
