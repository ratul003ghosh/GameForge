package com.playverse.games.penfight;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.model.Difficulty;
import com.playverse.games.common.AbstractRound;
import com.playverse.games.common.AiDecisionDebug;
import com.playverse.games.common.AiPersonality;
import com.playverse.games.common.AiTurnState;
import com.playverse.games.common.IllegalMoveException;
import com.playverse.games.common.Move;
import com.playverse.games.common.PhysicsRound;
import com.playverse.games.common.RoundContext;

import java.util.List;
import java.util.Random;

/**
 * Common logic for flick games: launching pens, stepping the world, building
 * frames,
 * and the bot's "try many shots on a copy and keep the best one" planner.
 */
public abstract class AbstractPhysicsRound extends AbstractRound implements PhysicsRound {

    public static final double MAX_SPEED = 150;
    /** Half the length of a pen's axis, and its thickness (as a radius). */
    public static final double PEN_HALF = 12.5;
    public static final double PEN_RADIUS = 1.5;

    protected PhysicsWorld world;
    protected int turnSeat;
    protected boolean moving;
    protected String shooter;
    protected volatile AiTurnState aiTurnState = AiTurnState.WAITING_FOR_TURN;
    protected volatile AiDecisionDebug lastAiDebug;

    protected AbstractPhysicsRound(RoundContext context, PhysicsWorld world) {
        super(context);
        this.world = world;
    }

    protected AbstractPhysicsRound(AbstractPhysicsRound other) {
        super(other);
        this.world = other.world.copy();
        this.turnSeat = other.turnSeat;
        this.moving = other.moving;
        this.shooter = other.shooter;
        this.aiTurnState = other.aiTurnState;
        this.lastAiDebug = other.lastAiDebug;
    }

    /**
     * The pen the current player will flick (Bullseye puts a fresh one down each
     * shot).
     */
    protected abstract Body penForShot(String playerId);

    /** A pen left the playing area. */
    protected abstract void onFall(Body body);

    /** Everything stopped moving: score the shot and pass the turn. */
    protected abstract void onRest();

    /** Shots worth trying for the current player. */
    protected abstract List<Move.Flick> candidateShots(Random random);

    /** How good the settled position is for {@code playerId}; higher is better. */
    protected abstract double evaluate(String playerId);

    @Override
    public String currentPlayer() {
        return isOver() ? null : players.get(turnSeat);
    }

    @Override
    public boolean isMoving() {
        return moving;
    }

    @Override
    public void apply(String playerId, Move move) {
        requireTurn(playerId);
        if (moving) {
            throw new IllegalMoveException("Wait for the pens to stop");
        }
        if (!(move instanceof Move.Flick(double vx, double vy))) {
            throw new IllegalMoveException("Flick your pen to move");
        }
        double speed = Math.hypot(vx, vy);
        if (speed < 5) {
            throw new IllegalMoveException("Pull back further to flick");
        }
        if (speed > MAX_SPEED) {
            vx = vx / speed * MAX_SPEED;
            vy = vy / speed * MAX_SPEED;
        }
        Body pen = penForShot(playerId);
        aimPen(pen, vx, vy);
        pen.launch(vx, vy);
        shooter = playerId;
        moving = true;
    }

    /** Half the length of this game's pens. */
    protected double penHalf() {
        return PEN_HALF;
    }

    /**
     * Hook for turning the pen before it is flicked; Desk Duel pens keep their
     * angle.
     */
    protected void aimPen(Body pen, double vx, double vy) {
    }

    @Override
    public void step(double dt) {
        if (!moving) {
            return;
        }
        world.step(dt, this::onFall);
        if (!world.isMoving()) {
            world.stopAll();
            moving = false;
            onRest();
        }
    }

    /** Runs the current shot to completion without animation (bots and tests). */
    public void runToRest() {
        while (moving) {
            step(PhysicsWorld.DT * 8);
        }
    }

    @Override
    public ArrayNode frame() {
        ArrayNode array = JSON.arrayNode();
        for (Body body : world.bodies()) {
            ObjectNode node = array.addObject();
            node.put("id", body.id());
            node.put("owner", body.owner());
            node.put("x", Math.round(body.x() * 100) / 100.0);
            node.put("y", Math.round(body.y() * 100) / 100.0);
            node.put("a", Math.round(body.angle() * 1000) / 1000.0);
            node.put("out", body.isOut());
        }
        return array;
    }

    @Override
    public ArrayNode hits() {
        ArrayNode array = JSON.arrayNode();
        for (PhysicsWorld.Hit hit : world.drainHits()) {
            ObjectNode node = array.addObject();
            node.put("x", Math.round(hit.x() * 10) / 10.0);
            node.put("y", Math.round(hit.y() * 10) / 10.0);
            node.put("i", Math.round(hit.strength() * 100) / 100.0);
        }
        return array;
    }

    protected ObjectNode physicsView() {
        ObjectNode view = baseView();
        view.put("width", world.maxX() - world.minX());
        view.put("height", world.maxY() - world.minY());
        view.put("shape", world.isRound() ? "round" : "rect");
        view.put("penHalf", penHalf());
        view.put("penRadius", PEN_RADIUS);
        view.put("maxSpeed", MAX_SPEED);
        view.put("friction", PhysicsWorld.FRICTION);
        view.put("moving", moving);
        view.set("bodies", frame());
        if (lastAiDebug != null) {
            ObjectNode dbg = view.putObject("aiDebug");
            dbg.put("playerId", lastAiDebug.playerId());
            dbg.put("difficulty", lastAiDebug.difficulty());
            dbg.put("personality", lastAiDebug.personality());
            dbg.put("target", lastAiDebug.target());
            dbg.put("candidatesEvaluated", lastAiDebug.candidatesEvaluated());
            dbg.put("selectedAngleDeg", lastAiDebug.selectedAngleDeg());
            dbg.put("selectedPowerPct", lastAiDebug.selectedPowerPct());
            dbg.put("evaluationScore", lastAiDebug.evaluationScore());
            dbg.put("expectedKnockout", lastAiDebug.expectedKnockout());
            dbg.put("turnState", aiTurnState.name());
        } else {
            ObjectNode dbg = view.putObject("aiDebug");
            dbg.put("turnState", aiTurnState.name());
        }
        return view;
    }

    public AiTurnState aiTurnState() {
        return aiTurnState;
    }

    public void setAiTurnState(AiTurnState state) {
        if (state != null) {
            this.aiTurnState = state;
        }
    }

    public AiDecisionDebug lastAiDebug() {
        return lastAiDebug;
    }

    public void recordAiDebug(AiDecisionDebug debug) {
        this.lastAiDebug = debug;
    }

    protected AiPersonality aiPersonality() {
        return AiPersonality.BALANCED;
    }

    protected double evaluate(String playerId, Difficulty difficulty) {
        return evaluate(playerId);
    }

    protected String primaryTargetName(String playerId) {
        return "Opponent";
    }

    protected int outCount() {
        int out = 0;
        for (Body b : world.bodies()) {
            if (!"obstacle".equals(b.owner()) && b.isOut())
                out++;
        }
        return out;
    }

    // ------------------------------------------------------------------ bots

    @Override
    public Move chooseBotMove(Difficulty difficulty, Random random) {
        String me = currentPlayer();
        int tries = switch (difficulty) {
            case EASY -> 8;
            case NORMAL -> 28;
            case HARD -> 84;
        };
        int beforeOut = outCount();
        List<Move.Flick> candidates = candidateShots(random);
        int evaluated = Math.min(tries, candidates.size());
        Move.Flick best = candidates.get(0);
        double bestScore = Double.NEGATIVE_INFINITY;
        boolean bestExpectedKo = false;

        for (int i = 0; i < evaluated; i++) {
            Move.Flick shot = candidates.get(i);
            AbstractPhysicsRound sim = (AbstractPhysicsRound) copy();
            sim.apply(me, shot);
            sim.runToRest();
            double score = sim.evaluate(me, difficulty);
            if (score > bestScore) {
                bestScore = score;
                best = shot;
                Body simMine = sim.world.find(me);
                boolean mineSafe = simMine != null && !simMine.isOut();
                bestExpectedKo = mineSafe && sim.outCount() > beforeOut;
            }
        }

        Move.Flick finalShot = withHandShake(best, difficulty, aiPersonality(), random);
        double angleDeg = Math.round(Math.toDegrees(Math.atan2(finalShot.vy(), finalShot.vx())) * 10.0) / 10.0;
        int powerPct = (int) Math.round(Math.hypot(finalShot.vx(), finalShot.vy()) / MAX_SPEED * 100.0);
        this.lastAiDebug = new AiDecisionDebug(
                me,
                difficulty.name(),
                aiPersonality().name(),
                primaryTargetName(me),
                evaluated,
                angleDeg,
                powerPct,
                Math.round(bestScore * 100.0) / 100.0,
                bestExpectedKo,
                AiTurnState.SELECTING_SHOT);
        return finalShot;
    }

    /**
     * Bots are not perfect: add aiming and power variance depending on difficulty
     * and personality.
     */
    private static Move.Flick withHandShake(Move.Flick shot, Difficulty difficulty, AiPersonality personality,
            Random random) {
        double angleError = switch (difficulty) {
            case EASY -> 0.22;
            case NORMAL -> 0.055;
            case HARD -> 0.008;
        };
        double powerError = switch (difficulty) {
            case EASY -> 0.26;
            case NORMAL -> 0.08;
            case HARD -> 0.012;
        };
        if (personality == AiPersonality.PRECISION) {
            angleError *= 0.65;
            powerError *= 0.7;
        }
        double angle = Math.atan2(shot.vy(), shot.vx()) + random.nextGaussian() * angleError;
        double speed = Math.hypot(shot.vx(), shot.vy()) * (1 + random.nextGaussian() * powerError);
        speed = Math.max(10, Math.min(MAX_SPEED, speed));
        return new Move.Flick(Math.cos(angle) * speed, Math.sin(angle) * speed);
    }

    protected static Move.Flick aimAt(double fromX, double fromY, double toX, double toY, double speed) {
        double angle = Math.atan2(toY - fromY, toX - fromX);
        speed = Math.max(10, Math.min(MAX_SPEED, speed));
        return new Move.Flick(Math.cos(angle) * speed, Math.sin(angle) * speed);
    }
}
