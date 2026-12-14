package com.playverse.games;

import com.playverse.games.common.Move;
import com.playverse.games.common.RoundContext;
import com.playverse.games.dotsboxes.DotsAndBoxesRound;
import com.playverse.shared.model.Difficulty;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class DotsAndBoxesAITest {

    @Test
    @DisplayName("Dots & Boxes AI detects completed boxes and awards extra turn")
    void testBoxCaptureAndExtraTurn() {
        RoundContext ctx = new RoundContext(List.of("kai", "ai"), Map.of("kai", "Kai", "ai", "The Architect"), new Random(1));
        DotsAndBoxesRound round = new DotsAndBoxesRound(ctx);

        // Draw 3 sides of top-left box (r=0, c=0)
        // H(0,0) = 0, V(0,0) = 0, H(1,0) = n (=4)
        round.apply("kai", new Move.Line('H', 0));
        round.apply("ai", new Move.Line('V', 0));
        round.apply("kai", new Move.Line('H', 4));

        // Now it's AI's turn, and V(0,1) = 1 closes box (0,0)!
        assertEquals("ai", round.currentPlayer());
        Move aiMove = round.chooseBotMove(Difficulty.HARD, new Random(5));
        assertEquals(new Move.Line('V', 1), aiMove, "AI must close the completed 4th edge");

        round.apply("ai", aiMove);
        assertEquals(1, round.livePoints().get("ai"), "AI must score 1 closed box");
        assertEquals("ai", round.currentPlayer(), "Closing a box must grant an extra turn");
    }

    @Test
    @DisplayName("All Dots & Boxes AI difficulties complete a full game with legal moves")
    void testFullGameLegalMovesAcrossDifficulties() {
        for (Difficulty diff : Difficulty.values()) {
            RoundContext ctx = new RoundContext(List.of("p1", "p2"), Map.of("p1", "Kai", "p2", "Bot"), new Random(11));
            DotsAndBoxesRound round = new DotsAndBoxesRound(ctx);
            int guard = 0;
            while (!round.isOver() && guard++ < 100) {
                Move move = round.chooseBotMove(diff, new Random(guard));
                round.apply(round.currentPlayer(), move);
            }
            assertTrue(round.isOver(), "Game must finish cleanly for difficulty " + diff);
            int totalBoxes = round.livePoints().values().stream().mapToInt(Integer::intValue).sum();
            assertEquals(16, totalBoxes, "All 16 boxes on 4x4 grid must be claimed");
        }
    }
}
