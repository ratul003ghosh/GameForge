package com.playverse.games;

import com.playverse.games.common.AiDecisionDebug;
import com.playverse.games.common.AiPersonality;
import com.playverse.games.common.Move;
import com.playverse.games.common.RoundContext;
import com.playverse.games.penfight.AbstractPhysicsRound;
import com.playverse.games.penfight.Body;
import com.playverse.games.penfight.DeskDuelRound;
import com.playverse.games.penfight.PenFightScenario;
import com.playverse.games.penfight.PenFightScenarioGenerator;
import com.playverse.shared.model.Difficulty;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class PenFightScenarioAndAITest {

    @Test
    @DisplayName("Championship scenarios enforce fair classic rules and reproducible seeds")
    void testScenarioReproducibilityAndFairness() {
        PenFightScenario s1 = PenFightScenarioGenerator.generate(
                PenFightScenario.Policy.CHAMPIONSHIP, 987654321L, "The Champion");
        PenFightScenario s2 = PenFightScenarioGenerator.generate(
                PenFightScenario.Policy.CHAMPIONSHIP, 987654321L, "The Champion");

        assertEquals(s1, s2, "Same seed must produce identical scenario");
        assertEquals("classic", s1.mode(), "Championship scenario must use classic rules");
        assertEquals("The Champion", s1.opponentName());

        List<String> players = List.of("p1", "p2");
        List<Body> b1 = PenFightScenarioGenerator.createStartingBodies(s1, players, new Random(s1.seed()));
        List<Body> b2 = PenFightScenarioGenerator.createStartingBodies(s2, players, new Random(s2.seed()));
        assertEquals(2, b1.size());
        assertEquals(b1.get(0).x(), b2.get(0).x(), 1e-6);
        assertEquals(b1.get(1).y(), b2.get(1).y(), 1e-6);

        double dist = Math.hypot(b1.get(0).x() - b1.get(1).x(), b1.get(0).y() - b1.get(1).y());
        assertTrue(dist >= 20.0, "Starting pens must not overlap");
    }

    @Test
    @DisplayName("Pen Fight AI evaluates on isolated copies without mutating live world and settles cleanly")
    void testAiDoesNotMutateLiveWorldAndExecutesCleanly() {
        Map<String, Object> props = Map.of(
                "scenarioPolicy", "CHAMPIONSHIP",
                "scenarioSeed", 12345L,
                "personality", "AGGRESSIVE",
                "difficulty", Difficulty.HARD
        );
        RoundContext ctx = new RoundContext(List.of("bot1", "p2"), Map.of("bot1", "The Champion", "p2", "Kai"),
                new Random(42L), props);
        DeskDuelRound round = new DeskDuelRound(ctx);

        String preJson = round.view("bot1").toString();
        Move move = round.chooseBotMove(Difficulty.HARD, new Random(7L));
        String postChoiceJson = round.view("bot1").get("bodies").toString();

        // Choosing the bot move must NOT move pens in the live world
        assertTrue(preJson.contains(postChoiceJson), "Live bodies must remain untouched during AI candidate simulation");

        assertInstanceOf(Move.Flick.class, move);
        Move.Flick flick = (Move.Flick) move;
        double speed = Math.hypot(flick.vx(), flick.vy());
        assertTrue(speed >= 5.0 && speed <= AbstractPhysicsRound.MAX_SPEED + 1e-6, "Shot speed within legal limits");

        AiDecisionDebug debug = round.lastAiDebug();
        assertNotNull(debug);
        assertEquals("HARD", debug.difficulty());
        assertEquals(AiPersonality.AGGRESSIVE.name(), debug.personality());
        assertTrue(debug.candidatesEvaluated() > 28, "Hard AI should evaluate wide candidate pool");

        // Apply through shared round action & run to rest
        round.apply("bot1", flick);
        assertTrue(round.isMoving());
        round.runToRest();
        assertFalse(round.isMoving(), "Physics must settle cleanly");
    }

    @Test
    @DisplayName("Easy, Normal, and Hard Pen Fight AI evaluate distinctly sized candidate sets")
    void testDifficultyEvaluationBudgets() {
        RoundContext ctx = new RoundContext(List.of("bot1", "p2"), Map.of("bot1", "Bot", "p2", "Kai"), new Random(9L));
        DeskDuelRound easyRound = new DeskDuelRound(ctx);
        easyRound.chooseBotMove(Difficulty.EASY, new Random(1L));
        int easyCands = easyRound.lastAiDebug().candidatesEvaluated();

        DeskDuelRound normalRound = new DeskDuelRound(ctx);
        normalRound.chooseBotMove(Difficulty.NORMAL, new Random(1L));
        int normalCands = normalRound.lastAiDebug().candidatesEvaluated();

        DeskDuelRound hardRound = new DeskDuelRound(ctx);
        hardRound.chooseBotMove(Difficulty.HARD, new Random(1L));
        int hardCands = hardRound.lastAiDebug().candidatesEvaluated();

        assertTrue(easyCands < normalCands, "Normal AI must evaluate more shots than Easy");
        assertTrue(normalCands < hardCands, "Hard AI must evaluate more shots than Normal");
    }
}
