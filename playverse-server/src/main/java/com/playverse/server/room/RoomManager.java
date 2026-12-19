package com.playverse.server.room;

import com.playverse.shared.model.Difficulty;
import com.playverse.shared.model.GameType;
import com.playverse.shared.protocol.Protocol;
import com.playverse.server.config.ArenaProperties;
import com.playverse.server.net.ClientSession;
import com.playverse.server.net.Messages;
import com.playverse.server.persistence.MatchHistoryService;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/**
 * Creates, finds and cleans up rooms. The room map is a ConcurrentHashMap because it is read
 * and written from many threads at once: TCP client threads, WebSocket threads, room threads
 * (when a room closes itself) and the scheduler (cleanup).
 */
@Component
public class RoomManager {

    private static final Logger log = LoggerFactory.getLogger(RoomManager.class);
    private static final long IDLE_LIMIT_MS = 20 * 60 * 1000L;

    private final Map<String, GameRoom> rooms = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final Executor aiExecutor;
    private final MatchHistoryService history;
    private final ArenaProperties properties;

    public RoomManager(@Qualifier("aiExecutor") Executor aiExecutor, MatchHistoryService history,
                       ArenaProperties properties) {
        this.aiExecutor = aiExecutor;
        this.history = history;
        this.properties = properties;
    }

    /**
     * Opens a new room with {@code session} as host.
     *
     * @param startNow start the match right away (quick play against bots)
     */
    public void create(ClientSession session, GameType game, Difficulty difficulty, int rounds,
                       boolean isPublic, int bots, boolean startNow) {
        create(session, game, difficulty, rounds, isPublic, bots, startNow, "classic", "office", 15, "ffa");
    }

    public void create(ClientSession session, GameType game, Difficulty difficulty, int rounds,
                       boolean isPublic, int bots, boolean startNow,
                       String mode, String desk, int timer, String teams) {
        RoomSettings settings = new RoomSettings(game, difficulty, rounds, isPublic, mode, desk, timer, teams);
        createWithSettings(session, settings, bots, startNow);
    }

    public void createWithSettings(ClientSession session, RoomSettings settings, int bots, boolean startNow) {
        if (rooms.size() >= properties.game().maxRooms()) {
            session.send(Messages.error("SERVER_FULL", "The server has too many rooms open. Try again in a minute."));
            return;
        }
        leaveCurrent(session);
        int botCount = Math.max(0, Math.min(GameRoom.MAX_SEATS - 1, bots));
        GameRoom room;
        String code;
        do {
            code = newCode();
            room = new GameRoom(code, settings, aiExecutor, history, properties.game(), this::onRoomClosed);
        } while (rooms.putIfAbsent(code, room) != null);
        log.info("Room {} created by {} ({}, {} bots, {} mode, {} desk, {} diff, champRound={})",
                code, session.name(), settings.game(), botCount, settings.mode(), settings.desk(),
                settings.difficulty(), settings.championshipRound());
        room.open(session, botCount, startNow);
    }

    public void join(ClientSession session, String rawCode) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase();
        GameRoom room = rooms.get(code);
        if (room == null) {
            session.send(Messages.error("NO_SUCH_ROOM", "No room has the code " + (code.isEmpty() ? "you entered" : code)
                    + ". Check the code with your friend."));
            return;
        }
        if (code.equals(session.roomCode())) {
            return;
        }
        leaveCurrent(session);
        room.join(session);
    }

    public void leaveCurrent(ClientSession session) {
        GameRoom room = roomOf(session);
        if (room != null) {
            room.leave(session);
        }
    }

    public void disconnected(ClientSession session) {
        GameRoom room = roomOf(session);
        if (room != null) {
            room.disconnected(session);
        }
    }

    public GameRoom roomOf(ClientSession session) {
        String code = session.roomCode();
        return code == null ? null : rooms.get(code);
    }

    /** Public rooms still waiting for players, newest first. */
    public List<RoomSummary> publicRooms() {
        return rooms.values().stream()
                .map(GameRoom::summary)
                .filter(s -> s.isPublic() && s.status() == RoomStatus.LOBBY && s.players() < s.maxPlayers())
                .sorted(Comparator.comparingLong(RoomSummary::lastActivity).reversed())
                .limit(30)
                .toList();
    }

    public List<RoomSummary> allRooms() {
        return rooms.values().stream().map(GameRoom::summary).toList();
    }

    public int roomCount() {
        return rooms.size();
    }

    /** Runs on Spring's scheduler thread every 30 seconds. */
    @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
    public void sweepIdleRooms() {
        rooms.values().forEach(room -> room.sweep(IDLE_LIMIT_MS));
    }

    private void onRoomClosed(GameRoom room) {
        rooms.remove(room.code(), room);
    }

    private String newCode() {
        StringBuilder sb = new StringBuilder(Protocol.ROOM_CODE_LENGTH);
        for (int i = 0; i < Protocol.ROOM_CODE_LENGTH; i++) {
            sb.append(Protocol.ROOM_CODE_ALPHABET.charAt(random.nextInt(Protocol.ROOM_CODE_ALPHABET.length())));
        }
        return sb.toString();
    }

    @PreDestroy
    public void shutdown() {
        rooms.values().forEach(GameRoom::shutdownNow);
        rooms.clear();
    }
}
