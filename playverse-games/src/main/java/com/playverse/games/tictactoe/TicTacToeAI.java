package com.playverse.games.tictactoe;

import com.playverse.games.common.Move;
import com.playverse.shared.model.Difficulty;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Dedicated AI decision service for Tic-Tac-Toe, isolated from round state mutation and UI.
 */
public final class TicTacToeAI {

    private static final int[] CORNERS = {0, 2, 6, 8};
    private static final int[] EDGES = {1, 3, 5, 7};

    private TicTacToeAI() {
    }

    public static Move.Cell chooseMove(int[] board, int aiSeat, Difficulty difficulty, Random random) {
        return switch (difficulty) {
            case EASY -> getEasyMove(board, random);
            case NORMAL -> getNormalMove(board, aiSeat, random);
            case HARD -> getHardMove(board, aiSeat, random);
        };
    }

    /** Easy: selects a random legal move. */
    public static Move.Cell getEasyMove(int[] board, Random random) {
        List<Integer> free = freeCells(board);
        if (free.isEmpty()) {
            throw new IllegalStateException("No legal moves remaining");
        }
        return new Move.Cell(free.get(random.nextInt(free.size())));
    }

    /**
     * Normal: prioritizes immediate wins, blocks immediate threats, uses center/corner preference,
     * and allows occasional controlled mistakes.
     */
    public static Move.Cell getNormalMove(int[] board, int aiSeat, Random random) {
        List<Integer> free = freeCells(board);
        if (free.isEmpty()) {
            throw new IllegalStateException("No legal moves remaining");
        }
        int opponentSeat = 1 - aiSeat;

        // 1. Always take an immediate winning move if available
        Integer winMove = findImmediateWinningCell(board, aiSeat, free);
        if (winMove != null) {
            return new Move.Cell(winMove);
        }

        // Controlled mistake chance (~15%): skips block/optimal preference occasionally
        if (random.nextDouble() < 0.15) {
            return new Move.Cell(free.get(random.nextInt(free.size())));
        }

        // 2. Block immediate opponent winning move
        Integer blockMove = findImmediateWinningCell(board, opponentSeat, free);
        if (blockMove != null) {
            return new Move.Cell(blockMove);
        }

        // 3. Strategic positional preference: center -> open corners -> open edges
        if (board[4] < 0) {
            return new Move.Cell(4);
        }
        List<Integer> openCorners = new ArrayList<>();
        for (int c : CORNERS) {
            if (board[c] < 0) openCorners.add(c);
        }
        if (!openCorners.isEmpty()) {
            return new Move.Cell(openCorners.get(random.nextInt(openCorners.size())));
        }
        List<Integer> openEdges = new ArrayList<>();
        for (int e : EDGES) {
            if (board[e] < 0) openEdges.add(e);
        }
        if (!openEdges.isEmpty()) {
            return new Move.Cell(openEdges.get(random.nextInt(openEdges.size())));
        }
        return new Move.Cell(free.get(0));
    }

    /**
     * Hard: optimal Minimax (Negamax with Alpha-Beta pruning) over future board states.
     * Guarantees the AI never loses when playing optimally and handles draws properly.
     */
    public static Move.Cell getHardMove(int[] board, int aiSeat, Random random) {
        List<Integer> free = freeCells(board);
        if (free.isEmpty()) {
            throw new IllegalStateException("No legal moves remaining");
        }
        int[] copy = board.clone();
        int bestScore = Integer.MIN_VALUE;
        List<Integer> bestCells = new ArrayList<>();
        for (int cell : free) {
            copy[cell] = aiSeat;
            int score = -negamax(copy, 1 - aiSeat, 1, Integer.MIN_VALUE + 1, Integer.MAX_VALUE);
            copy[cell] = -1;
            if (score > bestScore) {
                bestScore = score;
                bestCells.clear();
                bestCells.add(cell);
            } else if (score == bestScore) {
                bestCells.add(cell);
            }
        }
        return new Move.Cell(bestCells.get(random.nextInt(bestCells.size())));
    }

    private static Integer findImmediateWinningCell(int[] board, int seat, List<Integer> free) {
        int[] copy = board.clone();
        for (int cell : free) {
            copy[cell] = seat;
            boolean wins = TicTacToeRound.findWinLine(copy, seat) != null;
            copy[cell] = -1;
            if (wins) {
                return cell;
            }
        }
        return null;
    }

    private static int negamax(int[] b, int seat, int depth, int alpha, int beta) {
        if (TicTacToeRound.findWinLine(b, 1 - seat) != null) {
            return -(10 - depth);
        }
        if (isFull(b)) {
            return 0;
        }
        int best = Integer.MIN_VALUE + 1;
        for (int cell = 0; cell < 9; cell++) {
            if (b[cell] >= 0) {
                continue;
            }
            b[cell] = seat;
            int score = -negamax(b, 1 - seat, depth + 1, -beta, -alpha);
            b[cell] = -1;
            best = Math.max(best, score);
            alpha = Math.max(alpha, score);
            if (alpha >= beta) {
                break;
            }
        }
        return best;
    }

    private static boolean isFull(int[] b) {
        for (int value : b) {
            if (value < 0) return false;
        }
        return true;
    }

    private static List<Integer> freeCells(int[] b) {
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < b.length; i++) {
            if (b[i] < 0) free.add(i);
        }
        return free;
    }
}
