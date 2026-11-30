package com.playverse.games.penfight;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.model.Difficulty;
import com.playverse.shared.model.GameType;
import com.playverse.games.common.GameRound;
import com.playverse.games.common.Move;
import com.playverse.games.common.RoundContext;
import com.playverse.games.common.RoundOutcome;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Desk Duel: every player has one pen lying on the desk. On your turn you flick your own pen
 * into the others. Pens that slide off the edge are out. The last pen (or team) on the desk wins the round.
 */
public class DeskDuelRound extends AbstractPhysicsRound {

    public static final double WIDTH = 156;
    public static final double HEIGHT = 100;
    public static final double ROUND_RADIUS = 55;
    public static final double DONUT_INNER = 16;

    private final String desk;
    private final String mode;
    private final String teams;
    private final Difficulty difficulty;
    private final int turnLimit;
    private int turnsTaken;
    private final Map<String, Integer> knockouts = new HashMap<>();

    public DeskDuelRound(RoundContext context) {
        this(context,
                context.prop("desk", "office"),
                context.prop("mode", "classic"),
                context.prop("teams", "ffa"),
                context.prop("difficulty", Difficulty.NORMAL));
    }

    private DeskDuelRound(RoundContext context, String desk, String mode, String teams, Difficulty difficulty) {
        super(context, createWorld(desk, mode));
        this.desk = desk;
        this.mode = mode;
        this.teams = teams;
        this.difficulty = difficulty;

        boolean isRoundDesk = "round".equalsIgnoreCase(desk) || "donut".equalsIgnoreCase(desk);
        double cx = isRoundDesk ? ROUND_RADIUS : WIDTH / 2;
        double cy = isRoundDesk ? ROUND_RADIUS : HEIGHT / 2;
        double rx = isRoundDesk ? ("donut".equalsIgnoreCase(desk) ? 33 : 30) : 30;
        double ry = isRoundDesk ? ("donut".equalsIgnoreCase(desk) ? 33 : 30) : 28;

        int count = players.size();
        for (int i = 0; i < count; i++) {
            double around = -Math.PI / 2 + i * 2 * Math.PI / count;
            String id = players.get(i);
            double tilt = around + Math.PI / 2 + (context.random().nextDouble() - 0.5) * 0.9;
            world.add(new Body(id, id, cx + Math.cos(around) * rx,
                    cy + Math.sin(around) * ry, tilt, PEN_HALF, PEN_RADIUS, 1));
        }

        // Add obstacles in messy mode
        if ("messy".equalsIgnoreCase(mode)) {
            world.add(new Body("mug", "obstacle", cx - 22, cy - 14, 0, 0.1, 7.0, 999));
            world.add(new Body("tape", "obstacle", cx + 24, cy + 12, 0, 0.1, 6.0, 999));
            world.add(new Body("eraser", "obstacle", cx - 4, cy + 22, 0.4, 4.0, 3.5, 999));
        }

        turnLimit = 12 * count;
    }

    private static PhysicsWorld createWorld(String desk, String mode) {
        PhysicsWorld w;
        if ("donut".equalsIgnoreCase(desk)) {
            w = PhysicsWorld.donutTable(ROUND_RADIUS, DONUT_INNER);
        } else if ("round".equalsIgnoreCase(desk)) {
            w = PhysicsWorld.roundTable(ROUND_RADIUS);
        } else {
            w = new PhysicsWorld(0, 0, WIDTH, HEIGHT);
        }

        if ("ice".equalsIgnoreCase(mode)) {
            w.setFriction(16.0, 1.5);
        }
        return w;
    }

    private DeskDuelRound(DeskDuelRound other) {
        super(other);
        this.desk = other.desk;
        this.mode = other.mode;
        this.teams = other.teams;
        this.difficulty = other.difficulty;
        this.turnLimit = other.turnLimit;
        this.turnsTaken = other.turnsTaken;
        this.knockouts.putAll(other.knockouts);
    }

    @Override
    public GameType type() {
        return GameType.DESK_DUEL;
    }

    @Override
    protected Body penForShot(String playerId) {
        return world.find(playerId);
    }

    @Override
    protected void onFall(Body body) {
        String who = body.owner();
        if ("obstacle".equals(who)) return;
        if (shooter != null && !shooter.equals(who)) {
            knockouts.merge(shooter, 1, Integer::sum);
        }
        String text = who.equals(shooter)
                ? name(who) + " slid off the desk"
                : name(shooter) + " knocked " + name(who) + " off the desk";
        event("out", text, who);
    }

    @Override
    protected void onRest() {
        turnsTaken++;
        if ("shrinking".equalsIgnoreCase(mode) && turnsTaken > 0 && turnsTaken % Math.max(1, players.size()) == 0) {
            world.shrink(0.94);
            event("shrink", "⚠️ The desk is shrinking!", null);
        }
        advanceOrFinish();
    }

    @Override
    public void onTimeout() {
        event("skip", name(currentPlayer()) + " ran out of time", currentPlayer());
        turnsTaken++;
        advanceOrFinish();
    }

    private void advanceOrFinish() {
        List<String> alive = alivePlayers();
        boolean isTeams = "teams".equalsIgnoreCase(teams);

        if (isTeams) {
            // Team 0 = Blue (even seats in original players list), Team 1 = Red (odd seats)
            List<String> blueAlive = alive.stream().filter(id -> players.indexOf(id) % 2 == 0).toList();
            List<String> redAlive = alive.stream().filter(id -> players.indexOf(id) % 2 == 1).toList();

            if (blueAlive.isEmpty() || redAlive.isEmpty()) {
                if (blueAlive.isEmpty() && redAlive.isEmpty()) {
                    outcome = new RoundOutcome(List.of(), Map.of(), "Draw! All pens fell off!");
                } else if (redAlive.isEmpty()) {
                    Map<String, Integer> pts = new LinkedHashMap<>();
                    blueAlive.forEach(id -> pts.put(id, 1));
                    outcome = new RoundOutcome(blueAlive, pts, "🔵 Blue Team wins the round!");
                } else {
                    Map<String, Integer> pts = new LinkedHashMap<>();
                    redAlive.forEach(id -> pts.put(id, 1));
                    outcome = new RoundOutcome(redAlive, pts, "🔴 Red Team wins the round!");
                }
                return;
            }
        } else {
            if (alive.size() <= 1) {
                if (alive.isEmpty()) {
                    outcome = new RoundOutcome(List.of(), Map.of(), "Everyone fell off. It's a draw");
                } else {
                    String winner = alive.get(0);
                    if ("bounty".equalsIgnoreCase(mode)) {
                        Map<String, Integer> pts = new LinkedHashMap<>();
                        for (String p : players) {
                            int pPts = knockouts.getOrDefault(p, 0);
                            if (alive.contains(p)) pPts += 2; // +2 for surviving
                            if (pPts > 0) pts.put(p, pPts);
                        }
                        outcome = new RoundOutcome(alive, pts, name(winner) + " survived! " + name(winner) + " wins with bounty!");
                    } else {
                        outcome = new RoundOutcome(alive, Map.of(winner, 1), name(winner) + " is the last pen on the desk");
                    }
                }
                return;
            }
        }

        if (turnsTaken >= turnLimit) {
            outcome = new RoundOutcome(alive, Map.of(), "Time's up. " + alive.size() + " pens are still on the desk");
            return;
        }

        for (int i = 1; i <= players.size(); i++) {
            int seat = (turnSeat + i) % players.size();
            if (alive.contains(players.get(seat))) {
                turnSeat = seat;
                return;
            }
        }
    }

    private List<String> alivePlayers() {
        List<String> alive = new ArrayList<>();
        for (String player : players) {
            Body pen = world.find(player);
            if (pen != null && !pen.isOut()) {
                alive.add(player);
            }
        }
        return alive;
    }

    // ------------------------------------------------------------------ bots

    @Override
    protected List<Move.Flick> candidateShots(Random random) {
        String me = currentPlayer();
        Body mine = world.find(me);
        List<Move.Flick> shots = new ArrayList<>();
        boolean isTeams = "teams".equalsIgnoreCase(teams);
        int myTeam = players.indexOf(me) % 2;

        for (Body other : world.bodies()) {
            if (other.isOut() || other.owner().equals(me) || "obstacle".equals(other.owner())) {
                continue;
            }
            if (isTeams && players.indexOf(other.owner()) % 2 == myTeam) {
                // Don't target own teammate
                continue;
            }
            // Aim at target pen
            for (double along : new double[]{0, -0.65, 0.65}) {
                double tx = other.x() + Math.cos(other.angle()) * other.halfLength() * along;
                double ty = other.y() + Math.sin(other.angle()) * other.halfLength() * along;
                for (double offset : new double[]{0, -0.08, 0.08}) {
                    for (double power : new double[]{1.0, 0.85, 0.7, 0.55}) {
                        double angle = Math.atan2(ty - mine.y(), tx - mine.x()) + offset;
                        double speed = MAX_SPEED * power;
                        shots.add(new Move.Flick(Math.cos(angle) * speed, Math.sin(angle) * speed));
                    }
                }
            }
        }
        if (shots.isEmpty()) {
            shots.add(new Move.Flick(MAX_SPEED * 0.5, 0));
        }
        Collections.shuffle(shots, random);
        return shots;
    }

    @Override
    protected double evaluate(String playerId) {
        double score = 0;
        boolean isRoundDesk = "round".equalsIgnoreCase(desk) || "donut".equalsIgnoreCase(desk);
        double cx = isRoundDesk ? ROUND_RADIUS : WIDTH / 2;
        double cy = isRoundDesk ? ROUND_RADIUS : HEIGHT / 2;
        boolean isTeams = "teams".equalsIgnoreCase(teams);
        int myTeam = players.indexOf(playerId) % 2;

        for (Body body : world.bodies()) {
            if ("obstacle".equals(body.owner())) continue;
            double fromCentre = Math.hypot((body.x() - cx) * (HEIGHT / WIDTH), body.y() - cy) * 1.3;
            boolean isTeammate = isTeams && (players.indexOf(body.owner()) % 2 == myTeam);

            if (body.owner().equals(playerId) || isTeammate) {
                score += body.isOut() ? -60 : -fromCentre * 0.08;
            } else {
                score += body.isOut() ? 25 : fromCentre * 0.06;
            }
        }
        return score;
    }

    @Override
    public GameRound copy() {
        return new DeskDuelRound(this);
    }

    @Override
    public ObjectNode view(String viewerId) {
        ObjectNode view = physicsView();
        ArrayNode alive = view.putArray("alive");
        alivePlayers().forEach(alive::add);
        view.put("turnsTaken", turnsTaken);
        view.put("turnLimit", turnLimit);
        view.put("mode", mode);
        view.put("desk", desk);
        view.put("teams", teams);
        return view;
    }
}
