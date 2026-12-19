package com.playverse.games.tictactoe;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.model.Difficulty;
import com.playverse.shared.model.GameType;
import com.playverse.games.common.AbstractRound;
import com.playverse.games.common.GameRound;
import com.playverse.games.common.IllegalMoveException;
import com.playverse.games.common.Move;
import com.playverse.games.common.RoundContext;
import com.playverse.games.common.RoundOutcome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Classic 3x3 Tic-Tac-Toe. Seat 0 plays X and moves first, seat 1 plays O.
 * The bot uses minimax with alpha-beta pruning; easier levels sometimes play a random cell.
 */
public class TicTacToeRound extends AbstractRound {

    static final int[][] LINES = {
            {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
            {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
            {0, 4, 8}, {2, 4, 6}
    };

    private final int[] board;
    private int turnSeat;
    private int[] winLine;

    public TicTacToeRound(RoundContext context) {
        super(context);
        if (players.size() != 2) {
            throw new IllegalArgumentException("Tic-Tac-Toe needs exactly 2 players");
        }
        board = new int[9];
        Arrays.fill(board, -1);
        turnSeat = 0;
    }

    private TicTacToeRound(TicTacToeRound other) {
        super(other);
        board = other.board.clone();
        turnSeat = other.turnSeat;
        winLine = other.winLine == null ? null : other.winLine.clone();
    }

    @Override
    public GameType type() {
        return GameType.TIC_TAC_TOE;
    }

    @Override
    public String currentPlayer() {
        return isOver() ? null : players.get(turnSeat);
    }

    @Override
    public void apply(String playerId, Move move) {
        requireTurn(playerId);
        if (!(move instanceof Move.Cell(int cell))) {
            throw new IllegalMoveException("Pick a square to mark");
        }
        if (cell < 0 || cell > 8) {
            throw new IllegalMoveException("That square is not on the board");
        }
        if (board[cell] >= 0) {
            throw new IllegalMoveException("That square is already taken");
        }
        board[cell] = turnSeat;

        int[] line = findWinLine(board, turnSeat);
        if (line != null) {
            winLine = line;
            outcome = new RoundOutcome(List.of(playerId), Map.of(playerId, 1),
                    name(playerId) + " got three in a row");
        } else if (isFull(board)) {
            outcome = new RoundOutcome(List.of(), Map.of(), "It's a draw");
        } else {
            turnSeat = 1 - turnSeat;
        }
    }

    @Override
    public void onTimeout() {
        List<Integer> free = freeCells(board);
        apply(currentPlayer(), new Move.Cell(free.get(new Random().nextInt(free.size()))));
    }

    @Override
    public Move chooseBotMove(Difficulty difficulty, Random random) {
        return TicTacToeAI.chooseMove(board, turnSeat, difficulty, random);
    }

    static int[] findWinLine(int[] b, int seat) {
        for (int[] line : LINES) {
            if (b[line[0]] == seat && b[line[1]] == seat && b[line[2]] == seat) {
                return line;
            }
        }
        return null;
    }

    private static boolean isFull(int[] b) {
        for (int value : b) {
            if (value < 0) {
                return false;
            }
        }
        return true;
    }

    private static List<Integer> freeCells(int[] b) {
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < b.length; i++) {
            if (b[i] < 0) {
                free.add(i);
            }
        }
        return free;
    }

    @Override
    public GameRound copy() {
        return new TicTacToeRound(this);
    }

    @Override
    public ObjectNode view(String viewerId) {
        ObjectNode view = baseView();
        view.set("board", ownersArray(board));
        view.put("x", players.get(0));
        view.put("o", players.get(1));
        if (winLine != null) {
            view.set("winLine", intArray(winLine));
        }
        return view;
    }
}
