package com.playverse.games.penfight;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.model.Difficulty;
import com.playverse.shared.model.GameType;
import com.playverse.games.common.AiPersonality;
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
    private final AiPersonality personality;
    private final PenFightScenario scenario;
    private final int turnLimit;
    private int turnsTaken;
    private final Map<String, Integer> knockouts = new HashMap<>();

    public DeskDuelRound(RoundContext context) {
        this(context, resolveScenario(context), context.prop("teams", "ffa"), context.prop("difficulty", Difficulty.NORMAL));
    }

    private static PenFightScenario resolveScenario(RoundContext context) {
        PenFightScenario.Policy policy = PenFightScenario.Policy.parse(
                String.valueOf(context.props().getOrDefault("scenarioPolicy", "FREE_PLAY")),
                PenFightScenario.Policy.FREE_PLAY);
        Long seed = null;
        Object seedObj = context.props().get("scenarioSeed");
        if (seedObj instanceof Number n) {
            seed = n.longValue();
        } else if (seedObj instanceof String s && !s.isBlank()) {
            try {
                seed = Long.parseLong(s.trim());
            } catch (NumberFormatException ignored) {}
        }
        AiPersonality personality = AiPersonality.parse(
                String.valueOf(context.props().getOrDefault("personality", "BALANCED")),
                AiPersonality.BALANCED);
        String opponentName = String.valueOf(context.props().getOrDefault("opponentName", ""));

        boolean autoScenario = Boolean.parseBoolean(String.valueOf(context.props().getOrDefault("autoScenario", "false")));
        if (autoScenario || (policy == PenFightScenario.Policy.CHAMPIONSHIP && seed != null)) {
            PenFightScenario generated = PenFightScenarioGenerator.generate(policy, seed, opponentName);
            if (context.props().containsKey("personality")) {
                return new PenFightScenario(
                        generated.seed(), generated.scenarioId(), generated.title(), generated.description(),
                        generated.desk(), generated.environment(), generated.mode(), generated.formation(),
                        generated.opponentName(), personality, generated.policy());
            }
            return generated;
        }
        String desk = context.prop("desk", "office");
        String mode = context.prop("mode", "classic");
        return PenFightScenarioGenerator.fromSettings(desk, mode, seed, opponentName, personality, policy);
    }

    private DeskDuelRound(RoundContext context, PenFightScenario scenario, String teams, Difficulty difficulty) {
        super(context, createWorld(scenario.desk(), scenario.mode()));
        this.scenario = scenario;
        this.desk = scenario.desk();
        this.mode = scenario.mode();
        this.teams = teams;
        this.difficulty = difficulty;
        this.personality = scenario.personality();

        boolean isRoundDesk = "round".equalsIgnoreCase(desk) || "donut".equalsIgnoreCase(desk);
        double cx = isRoundDesk ? ROUND_RADIUS : WIDTH / 2;
        double cy = isRoundDesk ? ROUND_RADIUS : HEIGHT / 2;

        Random scenarioRng = new Random(scenario.seed());
        List<Body> startBodies = PenFightScenarioGenerator.createStartingBodies(scenario, players, scenarioRng);
        for (Body b : startBodies) {
            world.add(b);
        }

        // Add obstacles in messy mode
        if ("messy".equalsIgnoreCase(mode)) {
            world.add(new Body("mug", "obstacle", cx - 22, cy - 14, 0, 0.1, 7.0, 999));
            world.add(new Body("tape", "obstacle", cx + 24, cy + 12, 0, 0.1, 6.0, 999));
            world.add(new Body("eraser", "obstacle", cx - 4, cy + 22, 0.4, 4.0, 3.5, 999));
        }

        turnLimit = 12 * players.size();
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
        this.personality = other.personality;
        this.scenario = other.scenario;
        this.turnLimit = other.turnLimit;
        this.turnsTaken = other.turnsTaken;
        this.knockouts.putAll(other.knockouts);
    }

    public PenFightScenario scenario() {
        return scenario;
    }

    public Map<String, Integer> knockouts() {
        return Collections.unmodifiableMap(knockouts);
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
        boolean isTeams = "teams".equalsIgnoreCase(teams) || "rvb".equalsIgnoreCase(teams);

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
    protected AiPersonality aiPersonality() {
        return personality != null ? personality : AiPersonality.BALANCED;
    }

    @Override
    protected String primaryTargetName(String playerId) {
        Body mine = world.find(playerId);
        if (mine == null) return "Opponent";
        boolean isTeams = "teams".equalsIgnoreCase(teams) || "rvb".equalsIgnoreCase(teams);
        int myTeam = players.indexOf(playerId) % 2;
        String bestName = "Opponent";
        double bestDist = Double.MAX_VALUE;
        for (Body b : world.bodies()) {
            if (b.isOut() || b.owner().equals(playerId) || "obstacle".equals(b.owner())) continue;
            if (isTeams && players.indexOf(b.owner()) % 2 == myTeam) continue;
            double d = Math.hypot(b.x() - mine.x(), b.y() - mine.y());
            if (d < bestDist) {
                bestDist = d;
                bestName = name(b.owner());
            }
        }
        return bestName;
    }

    @Override
    protected List<Move.Flick> candidateShots(Random random) {
        String me = currentPlayer();
        Body mine = world.find(me);
        List<Move.Flick> shots = new ArrayList<>();
        if (mine == null) {
            shots.add(new Move.Flick(MAX_SPEED * 0.5, 0));
            return shots;
        }
        boolean isTeams = "teams".equalsIgnoreCase(teams) || "rvb".equalsIgnoreCase(teams);
        int myTeam = players.indexOf(me) % 2;

        for (Body other : world.bodies()) {
            if (other.isOut() || other.owner().equals(me) || "obstacle".equals(other.owner())) {
                continue;
            }
            if (isTeams && players.indexOf(other.owner()) % 2 == myTeam) {
                continue;
            }
            // Aim at center, tip, and tail of opponent pen across multiple deflection angles and speeds
            for (double along : new double[]{0, -0.7, 0.7}) {
                double tx = other.x() + Math.cos(other.angle()) * other.halfLength() * along;
                double ty = other.y() + Math.sin(other.angle()) * other.halfLength() * along;
                for (double offset : new double[]{0, -0.06, 0.06, -0.14, 0.14}) {
                    for (double power : new double[]{1.0, 0.85, 0.7, 0.55}) {
                        double angle = Math.atan2(ty - mine.y(), tx - mine.x()) + offset;
                        double speed = MAX_SPEED * power;
                        shots.add(new Move.Flick(Math.cos(angle) * speed, Math.sin(angle) * speed));
                    }
                }
            }
        }

        // Also include safe center-repositioning candidates (helpful when near edge or playing defensively)
        boolean isRoundDesk = "round".equalsIgnoreCase(desk) || "donut".equalsIgnoreCase(desk);
        double cx = isRoundDesk ? ROUND_RADIUS : WIDTH / 2;
        double cy = isRoundDesk ? ROUND_RADIUS : HEIGHT / 2;
        double toCenterAngle = Math.atan2(cy - mine.y(), cx - mine.x());
        for (double offset : new double[]{0, -0.25, 0.25}) {
            for (double power : new double[]{0.25, 0.4}) {
                shots.add(new Move.Flick(
                        Math.cos(toCenterAngle + offset) * (MAX_SPEED * power),
                        Math.sin(toCenterAngle + offset) * (MAX_SPEED * power)));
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
        return evaluate(playerId, difficulty != null ? difficulty : Difficulty.NORMAL);
    }

    @Override
    protected double evaluate(String playerId, Difficulty evalDiff) {
        double score = 0;
        boolean isRoundDesk = "round".equalsIgnoreCase(desk) || "donut".equalsIgnoreCase(desk);
        double cx = isRoundDesk ? ROUND_RADIUS : WIDTH / 2;
        double cy = isRoundDesk ? ROUND_RADIUS : HEIGHT / 2;
        boolean isTeams = "teams".equalsIgnoreCase(teams) || "rvb".equalsIgnoreCase(teams);
        int myTeam = players.indexOf(playerId) % 2;

        // Personality weight modulation (style without replacing intelligence)
        AiPersonality p = aiPersonality();
        double koWeight = switch (p) {
            case AGGRESSIVE -> 1.40;
            case DEFENSIVE -> 0.85;
            case OPPORTUNISTIC -> 1.20;
            case PRECISION -> 1.15;
            case BALANCED -> 1.0;
        };
        double selfSafeWeight = switch (p) {
            case AGGRESSIVE -> 0.80;
            case DEFENSIVE -> 1.45;
            case OPPORTUNISTIC -> 0.95;
            case PRECISION -> 1.25;
            case BALANCED -> 1.0;
        };

        for (Body body : world.bodies()) {
            if ("obstacle".equals(body.owner())) continue;
            boolean isAlly = body.owner().equals(playerId)
                    || (isTeams && players.indexOf(body.owner()) % 2 == myTeam);

            double edgeDist = distanceToDanger(body, isRoundDesk, cx, cy);
            double edgeRisk = Math.max(0, 18.0 - edgeDist) / 18.0; // 0 = safe center, 1 = on brink

            if (isAlly) {
                if (body.isOut()) {
                    score -= (evalDiff == Difficulty.EASY ? 55.0 : 95.0) * selfSafeWeight;
                } else if (evalDiff != Difficulty.EASY) {
                    // Self-preservation: penalize leaving own pen near edge or donut hole
                    double marginPenalty = evalDiff == Difficulty.HARD ? 22.0 : 10.0;
                    score -= edgeRisk * marginPenalty * selfSafeWeight;
                }
            } else {
                if (body.isOut()) {
                    score += (evalDiff == Difficulty.EASY ? 30.0 : 48.0) * koWeight;
                } else if (evalDiff != Difficulty.EASY) {
                    // Reward pushing opponent toward danger edge/donut hole
                    double trapBonus = evalDiff == Difficulty.HARD ? 16.0 : 8.0;
                    score += edgeRisk * trapBonus * koWeight;
                }
            }
        }
        return score;
    }

    private double distanceToDanger(Body body, boolean isRoundDesk, double cx, double cy) {
        if (isRoundDesk) {
            double r = world.maxX() / 2.0;
            double d = Math.hypot(body.x() - cx, body.y() - cy);
            double outerMargin = r - d;
            if (world.innerRadius() > 0) {
                double innerMargin = d - world.innerRadius();
                return Math.min(outerMargin, innerMargin);
            }
            return outerMargin;
        }
        double dx = Math.min(body.x() - world.minX(), world.maxX() - body.x());
        double dy = Math.min(body.y() - world.minY(), world.maxY() - body.y());
        return Math.min(dx, dy);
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
        ObjectNode koNode = view.putObject("knockouts");
        knockouts.forEach(koNode::put);
        if (scenario != null) {
            ObjectNode sc = view.putObject("scenario");
            sc.put("id", scenario.scenarioId());
            sc.put("title", scenario.title());
            sc.put("description", scenario.description());
            sc.put("seed", String.valueOf(scenario.seed()));
            sc.put("desk", scenario.desk());
            sc.put("environment", scenario.environment());
            sc.put("mode", scenario.mode());
            sc.put("formation", scenario.formation().name());
            sc.put("opponentName", scenario.opponentName());
            sc.put("personality", scenario.personality().name());
            sc.put("policy", scenario.policy().name());
        }
        return view;
    }
}
