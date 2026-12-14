package com.playverse.games;

import com.playverse.games.common.Move;
import com.playverse.games.common.RoundContext;
import com.playverse.games.tictactoe.TicTacToeAI;
import com.playverse.games.tictactoe.TicTacToeRound;
import com.playverse.shared.model.Difficulty;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class TicTacToeAITest {

    @Test
    @DisplayName("Normal and Hard Tic-Tac-Toe AI take immediate winning moves and block opponent wins")
    void testWinAndBlockDetection() {
        // AI (seat 1 = O) has O at 3, 4; cell 5 wins immediately. X threatens at 0, 1 -> 2.
        int[] winBoard = {
                0, 0, -1,
                1, 1, -1,
                -1, -1, -1
        };
        assertEquals(5, TicTacToeAI.chooseMove(winBoard, 1, Difficulty.NORMAL, new Random(1)).index());
        assertEquals(5, TicTacToeAI.chooseMove(winBoard, 1, Difficulty.HARD, new Random(1)).index());

        // No immediate win for O, but X threatens 0, 1 -> must block cell 2
        int[] blockBoard = {
                0, 0, -1,
                -1, 1, -1,
                -1, -1, -1
        };
        assertEquals(2, TicTacToeAI.chooseMove(blockBoard, 1, Difficulty.HARD, new Random(1)).index());
    }

    @Test
    @DisplayName("Hard Minimax Tic-Tac-Toe AI never loses against any legal human move sequence")
    void testHardMinimaxNeverLoses() {
        RoundContext ctx = new RoundContext(List.of("kai", "ai"), Map.of("kai", "Kai", "ai", "The Strategist"), new Random(1));
        TicTacToeRound initial = new TicTacToeRound(ctx);
        assertNeverLosesRecursive(initial, "kai", "ai");
    }

    private void assertNeverLosesRecursive(TicTacToeRound state, String humanId, String aiId) {
        if (state.isOver()) {
            assertFalse(state.outcome().winners().contains(humanId),
                    "Hard Minimax AI must never lose to any move sequence");
            return;
        }
        if (aiId.equals(state.currentPlayer())) {
            Move move = state.chooseBotMove(Difficulty.HARD, new Random(42));
            TicTacToeRound next = (TicTacToeRound) state.copy();
            next.apply(aiId, move);
            assertNeverLosesRecursive(next, humanId, aiId);
        } else {
            // Try every legal human cell
            for (int cell = 0; cell < 9; cell++) {
                try {
                    TicTacToeRound next = (TicTacToeRound) state.copy();
                    next.apply(humanId, new Move.Cell(cell));
                    assertNeverLosesRecursive(next, humanId, aiId);
                } catch (RuntimeException ignored) {
                    // Cell already occupied
                }
            }
        }
    }
}
