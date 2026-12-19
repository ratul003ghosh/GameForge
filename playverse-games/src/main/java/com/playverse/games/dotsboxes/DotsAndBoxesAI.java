package com.playverse.games.dotsboxes;

import com.playverse.games.common.Move;
import com.playverse.shared.model.Difficulty;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Dedicated AI decision service for Dots &amp; Boxes.
 * Implements distinct Easy, Normal, and Alpha-Beta Hard strategies that understand
 * the extra-turn rule on box completion and chain sacrifices.
 */
public final class DotsAndBoxesAI {

    private static final int HARD_MAX_DEPTH = 6;
    private static final int HARD_NODE_BUDGET = 4500;
    private static final long HARD_TIME_BUDGET_NS = 75_000_000L; // 75ms cap for responsiveness

    private DotsAndBoxesAI() {
    }

    public static Move.Line chooseMove(DotsAndBoxesRound round, Difficulty difficulty, Random random) {
        return switch (difficulty) {
            case EASY -> getEasyMove(round, random);
            case NORMAL -> getNormalMove(round, random);
            case HARD -> getHardMove(round, random);
        };
    }

    /**
     * Easy: captures an available box immediately when possible; otherwise selects
     * a reasonably safe legal move, occasionally making mild mistakes.
     */
    public static Move.Line getEasyMove(DotsAndBoxesRound round, Random random) {
        List<Move.Line> free = round.freeLines();
        if (free.isEmpty()) {
            throw new IllegalStateException("No legal moves remaining");
        }
        ClassifiedMoves classified = classify(round, free);
        if (!classified.completing.isEmpty()) {
            return classified.completing.get(random.nextInt(classified.completing.size()));
        }
        if (!classified.safe.isEmpty()) {
            // 75% safe, 25% random legal move (controlled occasional mistake)
            if (random.nextDouble() < 0.75) {
                return classified.safe.get(random.nextInt(classified.safe.size()));
            }
            return free.get(random.nextInt(free.size()));
        }
        return classified.risky.get(random.nextInt(classified.risky.size()));
    }

    /**
     * Normal: prioritizes completed boxes (preferring double-box closures), avoids
     * drawing the 3rd edge of a box, and when forced to sacrifice chooses smaller chains.
     */
    public static Move.Line getNormalMove(DotsAndBoxesRound round, Random random) {
        List<Move.Line> free = round.freeLines();
        if (free.isEmpty()) {
            throw new IllegalStateException("No legal moves remaining");
        }
        ClassifiedMoves classified = classify(round, free);
        if (!classified.completing.isEmpty()) {
            // Pick a completing move (preferring closing 2 boxes at once)
            classified.completing.sort(Comparator.comparingInt((Move.Line l) -> round.countSidesAround(l)[1]).reversed());
            int bestClose = round.countSidesAround(classified.completing.get(0))[1];
            List<Move.Line> top = classified.completing.stream()
                    .filter(l -> round.countSidesAround(l)[1] == bestClose)
                    .toList();
            return top.get(random.nextInt(top.size()));
        }
        if (!classified.safe.isEmpty()) {
            return classified.safe.get(random.nextInt(classified.safe.size()));
        }
        // Forced sacrifice: choose move that gives away the fewest boxes
        Move.Line best = classified.risky.get(0);
        int fewest = Integer.MAX_VALUE;
        for (Move.Line line : classified.risky) {
            int given = round.boxesGivenAway(line);
            if (given < fewest) {
                fewest = given;
                best = line;
            }
        }
        return best;
    }

    /**
     * Hard: depth- and node-bounded Alpha-Beta search accounting for extra turns
     * after box captures, double-box closures, and connected chain sacrifices.
     */
    public static Move.Line getHardMove(DotsAndBoxesRound round, Random random) {
        List<Move.Line> free = round.freeLines();
        if (free.isEmpty()) {
            throw new IllegalStateException("No legal moves remaining");
        }
        String aiPlayerId = round.currentPlayer();
        List<Move.Line> ordered = orderMovesForSearch(round, free);

        // Fast-path: if a move closes a box when there are no safe moves left or early chain is clear,
        // still evaluate top candidates with alpha-beta so hard-hearted sacrifices & double-dealing work.
        int maxCandidates = Math.min(ordered.size(), 18);
        int depth = free.size() <= 14 ? 8 : HARD_MAX_DEPTH;
        SearchBudget budget = new SearchBudget(HARD_NODE_BUDGET, System.nanoTime() + HARD_TIME_BUDGET_NS);

        double bestScore = Double.NEGATIVE_INFINITY;
        List<Move.Line> bestMoves = new ArrayList<>();
        double alpha = -1_000_000.0;
        double beta = 1_000_000.0;

        for (int i = 0; i < maxCandidates; i++) {
            Move.Line candidate = ordered.get(i);
            DotsAndBoxesRound next = (DotsAndBoxesRound) round.copy();
            next.apply(aiPlayerId, candidate);

            double score = alphaBeta(next, aiPlayerId, depth - 1, alpha, beta, budget);
            if (score > bestScore) {
                bestScore = score;
                bestMoves.clear();
                bestMoves.add(candidate);
            } else if (Math.abs(score - bestScore) < 1e-6) {
                bestMoves.add(candidate);
            }
            alpha = Math.max(alpha, bestScore);
            if (budget.exhausted()) {
                break;
            }
        }

        if (bestMoves.isEmpty()) {
            return ordered.get(0);
        }
        return bestMoves.get(random.nextInt(bestMoves.size()));
    }

    private static double alphaBeta(DotsAndBoxesRound state, String aiPlayerId, int depth,
                                    double alpha, double beta, SearchBudget budget) {
        budget.nodes++;
        if (state.isOver() || depth <= 0 || budget.exhausted()) {
            return evaluateState(state, aiPlayerId);
        }

        String current = state.currentPlayer();
        boolean maximizing = aiPlayerId.equals(current);
        List<Move.Line> free = state.freeLines();
        List<Move.Line> ordered = orderMovesForSearch(state, free);
        int branchLimit = Math.min(ordered.size(), depth >= 4 ? 10 : 8);

        if (maximizing) {
            double value = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < branchLimit; i++) {
                DotsAndBoxesRound child = (DotsAndBoxesRound) state.copy();
                child.apply(current, ordered.get(i));
                // Note: if child.currentPlayer() is still aiPlayerId (extra turn!), maximizing stays true automatically
                value = Math.max(value, alphaBeta(child, aiPlayerId, depth - 1, alpha, beta, budget));
                alpha = Math.max(alpha, value);
                if (alpha >= beta || budget.exhausted()) {
                    break;
                }
            }
            return value;
        } else {
            double value = Double.POSITIVE_INFINITY;
            for (int i = 0; i < branchLimit; i++) {
                DotsAndBoxesRound child = (DotsAndBoxesRound) state.copy();
                child.apply(current, ordered.get(i));
                value = Math.min(value, alphaBeta(child, aiPlayerId, depth - 1, alpha, beta, budget));
                beta = Math.min(beta, value);
                if (alpha >= beta || budget.exhausted()) {
                    break;
                }
            }
            return value;
        }
    }

    private static double evaluateState(DotsAndBoxesRound state, String aiPlayerId) {
        Map<String, Integer> pts = state.livePoints();
        int aiBoxes = pts.getOrDefault(aiPlayerId, 0);
        int bestOppBoxes = 0;
        for (Map.Entry<String, Integer> e : pts.entrySet()) {
            if (!e.getKey().equals(aiPlayerId)) {
                bestOppBoxes = Math.max(bestOppBoxes, e.getValue());
            }
        }
        double scoreDiff = (aiBoxes - bestOppBoxes) * 100.0;
        if (state.isOver()) {
            return scoreDiff + (aiBoxes > bestOppBoxes ? 500.0 : (aiBoxes < bestOppBoxes ? -500.0 : 0.0));
        }

        // Heuristic: account for immediate available 3-sided boxes (advantage to whoever holds the turn)
        int readyBoxes = 0;
        int threeSidedRisk = 0;
        int n = state.size();
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                int sides = state.sidesDrawn(r, c);
                if (sides == 3) readyBoxes++;
                else if (sides == 2) threeSidedRisk++;
            }
        }
        boolean aiTurn = aiPlayerId.equals(state.currentPlayer());
        double turnBonus = aiTurn ? (readyBoxes * 35.0) : -(readyBoxes * 35.0);
        // Slightly prefer states with fewer forced giveaways if opponent moves next
        double parityHint = (threeSidedRisk % 2 == 1 ? 3.0 : -3.0) * (aiTurn ? 1 : -1);
        return scoreDiff + turnBonus + parityHint;
    }

    private static List<Move.Line> orderMovesForSearch(DotsAndBoxesRound round, List<Move.Line> free) {
        ClassifiedMoves classified = classify(round, free);
        classified.completing.sort(Comparator.comparingInt((Move.Line l) -> round.countSidesAround(l)[1]).reversed());
        classified.risky.sort(Comparator.comparingInt(round::boxesGivenAway));

        List<Move.Line> ordered = new ArrayList<>(free.size());
        ordered.addAll(classified.completing);
        ordered.addAll(classified.safe);
        ordered.addAll(classified.risky);
        return ordered;
    }

    private static ClassifiedMoves classify(DotsAndBoxesRound round, List<Move.Line> free) {
        List<Move.Line> completing = new ArrayList<>();
        List<Move.Line> safe = new ArrayList<>();
        List<Move.Line> risky = new ArrayList<>();
        for (Move.Line line : free) {
            int[] around = round.countSidesAround(line);
            if (around[1] > 0) {
                completing.add(line);
            } else if (around[0] > 0) {
                risky.add(line);
            } else {
                safe.add(line);
            }
        }
        return new ClassifiedMoves(completing, safe, risky);
    }

    private record ClassifiedMoves(List<Move.Line> completing, List<Move.Line> safe, List<Move.Line> risky) {
    }

    private static final class SearchBudget {
        final int maxNodes;
        final long deadlineNs;
        int nodes;

        SearchBudget(int maxNodes, long deadlineNs) {
            this.maxNodes = maxNodes;
            this.deadlineNs = deadlineNs;
        }

        boolean exhausted() {
            return nodes >= maxNodes || (nodes % 64 == 0 && System.nanoTime() >= deadlineNs);
        }
    }
}
