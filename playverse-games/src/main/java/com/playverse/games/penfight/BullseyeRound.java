package com.playverse.games.penfight;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.model.GameType;
import com.playverse.games.common.GameRound;
import com.playverse.games.common.Move;
import com.playverse.games.common.RoundContext;
import com.playverse.games.common.RoundOutcome;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Bullseye: a round table with a target in the middle. Every player flicks one pen per round
 * ("end") from the start spot on the left toward the target. Pens can knock earlier pens away.
 * A pen that stops before the dashed line is taken off the table. When everyone has shot,
 * each pen scores by the ring its middle rests in.
 */
public class BullseyeRound extends AbstractPhysicsRound {

    public static final double TABLE_RADIUS = 90;
    public static final double TARGET_X = 90;
    public static final double TARGET_Y = 90;
    public static final double START_X = 24;
    public static final double START_Y = 90;
    public static final double LINE_X = 46;
    public static final double[] RING_RADII = {7, 14, 22, 31};
    public static final int[] RING_POINTS = {10, 5, 3, 1};

    private int shotsTaken;

    public BullseyeRound(RoundContext context) {
        super(context, PhysicsWorld.roundTable(TABLE_RADIUS));
    }

    private BullseyeRound(BullseyeRound other) {
        super(other);
        this.shotsTaken = other.shotsTaken;
    }

    @Override
    public GameType type() {
        return GameType.BULLSEYE;
    }

    @Override
    protected Body penForShot(String playerId) {
        Body pen = new Body(playerId + "#" + shotsTaken, playerId, START_X, START_Y, 0, penHalf(), PEN_RADIUS, 1);
        world.add(pen);
        return pen;
    }

    /** Bullseye pens are a little longer, so they read well on the big round table. */
    @Override
    protected double penHalf() {
        return 15;
    }

    @Override
    protected void aimPen(Body pen, double vx, double vy) {
        pen.pointAlong(vx, vy);
    }

    @Override
    protected void onFall(Body body) {
        event("out", name(body.owner()) + "'s pen slid off the table", body.owner());
    }

    @Override
    protected void onRest() {
        // Pens that never crossed the line are removed so the start spot stays clear.
        for (Body body : new ArrayList<>(world.bodies())) {
            if (!body.isOut() && body.x() < LINE_X) {
                world.remove(body);
                if (body.owner().equals(shooter)) {
                    event("short", name(shooter) + "'s pen stopped short of the line", shooter);
                }
            }
        }
        world.bodies().stream().filter(Body::isOut).toList().forEach(world::remove);
        Body mine = lastCapOf(shooter);
        if (mine != null && ringPoints(mine) == 10) {
            event("bullseye", name(shooter) + " hit the bullseye", shooter);
        }
        nextShot();
    }

    @Override
    public void onTimeout() {
        event("skip", name(currentPlayer()) + " ran out of time", currentPlayer());
        nextShot();
    }

    private void nextShot() {
        shotsTaken++;
        if (shotsTaken >= players.size()) {
            finish();
        } else {
            turnSeat = shotsTaken;
        }
    }

    private Body lastCapOf(String playerId) {
        Body found = null;
        for (Body body : world.bodies()) {
            if (body.owner().equals(playerId)) {
                found = body;
            }
        }
        return found;
    }

    static int ringPoints(Body body) {
        if (body.isOut()) {
            return 0;
        }
        double d = Math.hypot(body.x() - TARGET_X, body.y() - TARGET_Y);
        for (int i = 0; i < RING_RADII.length; i++) {
            if (d <= RING_RADII[i]) {
                return RING_POINTS[i];
            }
        }
        return 0;
    }

    private Map<String, Integer> currentPoints() {
        Map<String, Integer> points = new LinkedHashMap<>();
        players.forEach(p -> points.put(p, 0));
        for (Body body : world.bodies()) {
            points.merge(body.owner(), ringPoints(body), Integer::sum);
        }
        return points;
    }

    @Override
    public Map<String, Integer> livePoints() {
        return currentPoints();
    }

    private void finish() {
        Map<String, Integer> points = currentPoints();
        int best = points.values().stream().max(Integer::compare).orElse(0);
        List<String> winners = best == 0 ? List.of()
                : points.entrySet().stream().filter(e -> e.getValue() == best).map(Map.Entry::getKey).toList();
        String summary = winners.isEmpty() ? "Nobody scored this end"
                : winners.size() == 1 ? name(winners.get(0)) + " scored best this end with " + best
                : "Tied for the end on " + best;
        outcome = new RoundOutcome(winners, points, summary);
    }

    // ------------------------------------------------------------------ bots

    @Override
    protected List<Move.Flick> candidateShots(Random random) {
        List<Move.Flick> shots = new ArrayList<>();
        double distance = Math.hypot(TARGET_X - START_X, TARGET_Y - START_Y);
        double base = PhysicsWorld.speedForDistance(distance);
        // Draw shots aimed at (or just around) the centre.
        for (double dy : new double[]{0, -2, 2, -4, 4}) {
            for (double power : new double[]{1.0, 0.97, 1.03, 0.94, 1.06}) {
                shots.add(aimAt(START_X, START_Y, TARGET_X, TARGET_Y + dy, base * power));
            }
        }
        // Take-out shots at rival pens sitting in the rings.
        String me = currentPlayer();
        for (Body body : world.bodies()) {
            if (!body.owner().equals(me) && ringPoints(body) > 0) {
                double d = Math.hypot(body.x() - START_X, body.y() - START_Y);
                for (double extra : new double[]{25, 45, 70}) {
                    shots.add(aimAt(START_X, START_Y, body.x(), body.y(), PhysicsWorld.speedForDistance(d + extra)));
                }
            }
        }
        Collections.shuffle(shots, random);
        return shots;
    }

    @Override
    protected double evaluate(String playerId) {
        double score = 0;
        for (Body body : world.bodies()) {
            int pts = ringPoints(body);
            if (body.owner().equals(playerId)) {
                score += pts;
                score -= Math.hypot(body.x() - TARGET_X, body.y() - TARGET_Y) * 0.01;
            } else {
                score -= pts * 0.6;
            }
        }
        return score;
    }

    @Override
    public GameRound copy() {
        return new BullseyeRound(this);
    }

    @Override
    public ObjectNode view(String viewerId) {
        ObjectNode view = physicsView();
        ObjectNode target = view.putObject("target");
        target.put("x", TARGET_X);
        target.put("y", TARGET_Y);
        ArrayNode rings = target.putArray("rings");
        for (int i = 0; i < RING_RADII.length; i++) {
            ObjectNode ring = rings.addObject();
            ring.put("r", RING_RADII[i]);
            ring.put("points", RING_POINTS[i]);
        }
        view.put("startX", START_X);
        view.put("startY", START_Y);
        view.put("lineX", LINE_X);
        view.put("shotsTaken", shotsTaken);
        ObjectNode points = view.putObject("endPoints");
        currentPoints().forEach(points::put);
        return view;
    }
}
