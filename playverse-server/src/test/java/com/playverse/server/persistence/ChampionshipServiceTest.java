package com.playverse.server.persistence;

import com.playverse.server.persistence.ChampionshipService.ChampionshipSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "arena.tcp.enabled=false",
                "spring.datasource.url=jdbc:h2:mem:playversetest;DB_CLOSE_DELAY=-1"
        }
)
class ChampionshipServiceTest {

    @Autowired
    private ChampionshipService service;

    @Autowired
    private ChampionshipRecordRepository repository;

    @BeforeEach
    void cleanDb() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("Championship unlocks rounds sequentially, scores 3/1/0, awards Fragment 01 once at >=5 pts")
    void testChampionshipProgressionAndOneTimeReward() {
        ChampionshipSnapshot init = service.startNewRun("Kai", "NORMAL");
        assertEquals(0, init.totalPoints());
        assertEquals("AVAILABLE", init.rounds().get(0).status());
        assertEquals("LOCKED", init.rounds().get(1).status());
        assertEquals("LOCKED", init.rounds().get(2).status());
        assertFalse(init.reward().owned());

        // Attempting to submit Round 2 while locked does nothing
        ChampionshipSnapshot ignored = service.recordRoundResult("Kai", init.activeRunId(), 2, "WIN", "cheat");
        assertEquals(0, ignored.totalPoints());
        assertEquals("LOCKED", ignored.rounds().get(1).status());

        // Round 1 Win -> +3 pts, unlocks Round 2
        ChampionshipSnapshot afterR1 = service.recordRoundResult("Kai", init.activeRunId(), 1, "WIN", "Kai won (3 in a row)");
        assertEquals(3, afterR1.totalPoints());
        assertEquals("COMPLETED", afterR1.rounds().get(0).status());
        assertEquals("AVAILABLE", afterR1.rounds().get(1).status());
        assertEquals("LOCKED", afterR1.rounds().get(2).status());

        // Duplicate submission for Round 1 must NOT award points twice
        ChampionshipSnapshot dupR1 = service.recordRoundResult("Kai", init.activeRunId(), 1, "WIN", "dup");
        assertEquals(3, dupR1.totalPoints());

        // Round 2 Draw -> +1 pt (total 4), unlocks Round 3
        ChampionshipSnapshot afterR2 = service.recordRoundResult("Kai", init.activeRunId(), 2, "DRAW", "Kai 8 - 8 The Architect");
        assertEquals(4, afterR2.totalPoints());
        assertEquals("AVAILABLE", afterR2.rounds().get(2).status());

        // Round 3 Draw -> +1 pt (total 5) -> qualifies & awards Echo Fragment 01!
        ChampionshipSnapshot afterR3 = service.recordRoundResult("Kai", init.activeRunId(), 3, "DRAW", "Draw duel");
        assertEquals(5, afterR3.totalPoints());
        assertTrue(afterR3.runCompleted());
        assertTrue(afterR3.qualified(), "Exactly 5 points must qualify as Rewind Champion");
        assertFalse(afterR3.perfectChampionUnlocked());
        assertTrue(afterR3.reward().owned(), "Echo Fragment 01 must be awarded");
        assertTrue(afterR3.newlyAwardedFragment());

        // Refreshing preserves state & Round 3 seed
        ChampionshipSnapshot refreshed = service.getOrCreate("Kai");
        assertEquals(5, refreshed.totalPoints());
        assertTrue(refreshed.reward().owned());
        assertEquals(afterR3.round3Scenario().seed(), refreshed.round3Scenario().seed());

        // Re-running and getting 9/9 unlocks Perfect Champion without duplicating fragment
        ChampionshipSnapshot run2 = service.startNewRun("Kai", "HARD");
        service.recordRoundResult("Kai", run2.activeRunId(), 1, "WIN", "Win");
        service.recordRoundResult("Kai", run2.activeRunId(), 2, "WIN", "Win");
        ChampionshipSnapshot perfect = service.recordRoundResult("Kai", run2.activeRunId(), 3, "WIN", "Win");
        assertEquals(9, perfect.totalPoints());
        assertTrue(perfect.perfectChampionUnlocked(), "9/9 must unlock Perfect Champion");
        assertTrue(perfect.reward().owned());
        assertFalse(perfect.newlyAwardedFragment(), "Fragment 01 must only be awarded once");
    }

    @Test
    @DisplayName("Scoring below 5 points does not qualify or award Fragment 01")
    void testBelowThresholdRequiresRetry() {
        ChampionshipSnapshot run = service.startNewRun("KaiFail", "NORMAL");
        service.recordRoundResult("KaiFail", run.activeRunId(), 1, "WIN", "Win");   // 3
        service.recordRoundResult("KaiFail", run.activeRunId(), 2, "DRAW", "Draw"); // 4
        ChampionshipSnapshot end = service.recordRoundResult("KaiFail", run.activeRunId(), 3, "LOSS", "Loss"); // 4

        assertEquals(4, end.totalPoints());
        assertTrue(end.runCompleted());
        assertFalse(end.qualified(), "4/9 must NOT qualify");
        assertFalse(end.reward().owned(), "Fragment 01 must NOT be awarded below 5 pts");
    }
}
