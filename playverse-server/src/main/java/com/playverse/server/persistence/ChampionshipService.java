package com.playverse.server.persistence;

import com.playverse.games.penfight.PenFightScenario;
import com.playverse.games.penfight.PenFightScenarioGenerator;
import com.playverse.shared.model.Difficulty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Manages the Grand Rewind Championship lifecycle, standardized 3/1/0 scoring,
 * round locking/unlocking, reproducible Round 3 scenarios, and one-time Echo Fragment rewards.
 */
@Service
public class ChampionshipService {

    public static final int WIN_POINTS = 3;
    public static final int DRAW_POINTS = 1;
    public static final int LOSS_POINTS = 0;
    public static final int MAX_TOTAL_POINTS = 9;
    public static final int QUALIFY_THRESHOLD = 5;

    private final ChampionshipRecordRepository repository;

    public ChampionshipService(ChampionshipRecordRepository repository) {
        this.repository = repository;
    }

    public record RoundSnapshot(
            int roundNumber,
            String gameId,
            String gameName,
            String opponentName,
            String personality,
            String status,
            String outcome,
            String nativeResult,
            int points
    ) {}

    public record StoryReward(
            String fragmentId,
            String fragmentName,
            String abilityName,
            String abilityDescription,
            String noteTitle,
            String noteText,
            boolean owned,
            Instant awardedAt
    ) {}

    public record ChampionshipSnapshot(
            String playerName,
            String activeRunId,
            String difficulty,
            int currentRound,
            int totalPoints,
            int maxPoints,
            int qualifyThreshold,
            boolean runCompleted,
            boolean qualified,
            boolean perfectChampionUnlocked,
            boolean newlyAwardedFragment,
            List<RoundSnapshot> rounds,
            PenFightScenario round3Scenario,
            StoryReward reward
    ) {}

    @Transactional
    public synchronized ChampionshipSnapshot getOrCreate(String playerName) {
        ChampionshipRecord rec = findOrCreateRecord(playerName);
        if (rec.getActiveRunId() == null || rec.getActiveRunId().isBlank()) {
            initRun(rec, rec.getDifficulty());
            repository.save(rec);
        }
        return toSnapshot(rec, false);
    }

    @Transactional
    public synchronized ChampionshipSnapshot startNewRun(String playerName, String difficultyRaw) {
        ChampionshipRecord rec = findOrCreateRecord(playerName);
        Difficulty diff = Difficulty.parse(difficultyRaw, Difficulty.NORMAL);
        initRun(rec, diff.name());
        repository.save(rec);
        return toSnapshot(rec, false);
    }

    @Transactional
    public synchronized ChampionshipSnapshot setRoundInProgress(String playerName, int roundNumber) {
        ChampionshipRecord rec = findOrCreateRecord(playerName);
        if (rec.getActiveRunId() == null || rec.getActiveRunId().isBlank()) {
            initRun(rec, rec.getDifficulty());
        }
        if (roundNumber == 1 && "AVAILABLE".equals(rec.getR1Status())) {
            rec.setR1Status("IN_PROGRESS");
        } else if (roundNumber == 2 && "AVAILABLE".equals(rec.getR2Status())) {
            rec.setR2Status("IN_PROGRESS");
        } else if (roundNumber == 3 && "AVAILABLE".equals(rec.getR3Status())) {
            rec.setR3Status("IN_PROGRESS");
            ensureRound3Scenario(rec);
        }
        rec.setUpdatedAt(Instant.now());
        repository.save(rec);
        return toSnapshot(rec, false);
    }

    @Transactional
    public synchronized PenFightScenario getOrGenerateRound3Scenario(String playerName) {
        ChampionshipRecord rec = findOrCreateRecord(playerName);
        if (rec.getActiveRunId() == null || rec.getActiveRunId().isBlank()) {
            initRun(rec, rec.getDifficulty());
        }
        PenFightScenario scenario = ensureRound3Scenario(rec);
        repository.save(rec);
        return scenario;
    }

    @Transactional
    public synchronized ChampionshipSnapshot recordRoundResult(String playerName, String runId, int roundNumber,
                                                              String outcomeRaw, String nativeResult) {
        ChampionshipRecord rec = findOrCreateRecord(playerName);
        if (rec.getActiveRunId() == null || rec.getActiveRunId().isBlank()) {
            initRun(rec, rec.getDifficulty());
        }
        if (runId != null && !runId.isBlank() && !runId.equals(rec.getActiveRunId())) {
            // Stale run submission ignored safely
            return toSnapshot(rec, false);
        }

        String outcome = normalizeOutcome(outcomeRaw);
        int pts = pointsForOutcome(outcome);
        String safeNative = (nativeResult == null || nativeResult.isBlank())
                ? defaultNative(roundNumber, outcome)
                : nativeResult.trim();
        if (safeNative.length() > 175) {
            safeNative = safeNative.substring(0, 172) + "...";
        }

        boolean newlyAwardedFragment = false;

        if (roundNumber == 1) {
            // Prevent duplicate point awards if round 1 already completed
            if ("COMPLETED".equals(rec.getR1Status())) {
                return toSnapshot(rec, false);
            }
            rec.setR1Status("COMPLETED");
            rec.setR1Outcome(outcome);
            rec.setR1NativeResult(safeNative);
            rec.setR1Points(pts);
            if ("LOCKED".equals(rec.getR2Status())) {
                rec.setR2Status("AVAILABLE");
            }
            rec.setCurrentRound(2);
        } else if (roundNumber == 2) {
            if (!"COMPLETED".equals(rec.getR1Status()) || "COMPLETED".equals(rec.getR2Status())) {
                return toSnapshot(rec, false);
            }
            rec.setR2Status("COMPLETED");
            rec.setR2Outcome(outcome);
            rec.setR2NativeResult(safeNative);
            rec.setR2Points(pts);
            if ("LOCKED".equals(rec.getR3Status())) {
                rec.setR3Status("AVAILABLE");
                ensureRound3Scenario(rec);
            }
            rec.setCurrentRound(3);
        } else if (roundNumber == 3) {
            if (!"COMPLETED".equals(rec.getR2Status()) || "COMPLETED".equals(rec.getR3Status())) {
                return toSnapshot(rec, false);
            }
            rec.setR3Status("COMPLETED");
            rec.setR3Outcome(outcome);
            rec.setR3NativeResult(safeNative);
            rec.setR3Points(pts);
            rec.setCurrentRound(4);
            rec.setRunCompleted(true);
        } else {
            throw new IllegalArgumentException("Round must be 1, 2, or 3");
        }

        int total = Math.min(MAX_TOTAL_POINTS, rec.getR1Points() + rec.getR2Points() + rec.getR3Points());
        rec.setTotalPoints(total);
        rec.setQualified(total >= QUALIFY_THRESHOLD);

        if (rec.isRunCompleted()) {
            if (total >= QUALIFY_THRESHOLD) {
                rec.setChampionshipEverCompleted(true);
                if (!rec.isEchoFragmentAwarded()) {
                    rec.setEchoFragmentAwarded(true);
                    rec.setEchoFragmentAwardedAt(Instant.now());
                    newlyAwardedFragment = true;
                }
            }
            if (total == MAX_TOTAL_POINTS) {
                rec.setPerfectChampionUnlocked(true);
            }
        }

        rec.setUpdatedAt(Instant.now());
        repository.save(rec);
        return toSnapshot(rec, newlyAwardedFragment);
    }

    public static int pointsForOutcome(String outcome) {
        return switch (normalizeOutcome(outcome)) {
            case "WIN" -> WIN_POINTS;
            case "DRAW" -> DRAW_POINTS;
            default -> LOSS_POINTS;
        };
    }

    private static String normalizeOutcome(String raw) {
        if (raw == null) return "LOSS";
        String up = raw.trim().toUpperCase();
        if ("WIN".equals(up) || "WON".equals(up)) return "WIN";
        if ("DRAW".equals(up) || "TIE".equals(up)) return "DRAW";
        return "LOSS";
    }

    private static String defaultNative(int roundNumber, String outcome) {
        return switch (roundNumber) {
            case 1 -> "WIN".equals(outcome) ? "Kai won (3 in a row)" : ("DRAW".equals(outcome) ? "Draw match" : "The Strategist won");
            case 2 -> "WIN".equals(outcome) ? "Kai captured the most boxes" : ("DRAW".equals(outcome) ? "Tied boxes" : "The Architect captured more boxes");
            default -> "WIN".equals(outcome) ? "Kai was the last pen standing" : ("DRAW".equals(outcome) ? "Draw duel" : "The Champion took the desk");
        };
    }

    private ChampionshipRecord findOrCreateRecord(String playerName) {
        String safeName = (playerName == null || playerName.isBlank()) ? "Kai" : playerName.trim();
        if (safeName.length() > 32) safeName = safeName.substring(0, 32);
        String key = PlayerProfile.keyFor(safeName);
        String finalName = safeName;
        return repository.findByNameKey(key)
                .map(r -> {
                    r.setDisplayName(finalName);
                    return r;
                })
                .orElseGet(() -> new ChampionshipRecord(finalName));
    }

    private void initRun(ChampionshipRecord rec, String difficulty) {
        rec.setActiveRunId(UUID.randomUUID().toString().substring(0, 12));
        rec.setDifficulty((difficulty == null || difficulty.isBlank()) ? "NORMAL" : difficulty.toUpperCase());
        rec.setCurrentRound(1);
        rec.setR1Status("AVAILABLE");
        rec.setR1Outcome(null);
        rec.setR1NativeResult(null);
        rec.setR1Points(0);

        rec.setR2Status("LOCKED");
        rec.setR2Outcome(null);
        rec.setR2NativeResult(null);
        rec.setR2Points(0);

        rec.setR3Status("LOCKED");
        rec.setR3Outcome(null);
        rec.setR3NativeResult(null);
        rec.setR3Points(0);

        rec.setTotalPoints(0);
        rec.setRunCompleted(false);
        rec.setQualified(false);

        PenFightScenario scenario = PenFightScenarioGenerator.generate(
                PenFightScenario.Policy.CHAMPIONSHIP, null, "The Champion");
        rec.setR3ScenarioSeed(String.valueOf(scenario.seed()));
        rec.setR3ScenarioTitle(scenario.title());
        rec.setR3ScenarioDesk(scenario.desk());
        rec.setUpdatedAt(Instant.now());
    }

    private PenFightScenario ensureRound3Scenario(ChampionshipRecord rec) {
        Long seed = null;
        if (rec.getR3ScenarioSeed() != null && !rec.getR3ScenarioSeed().isBlank()) {
            try {
                seed = Long.parseLong(rec.getR3ScenarioSeed().trim());
            } catch (NumberFormatException ignored) {}
        }
        PenFightScenario scenario = PenFightScenarioGenerator.generate(
                PenFightScenario.Policy.CHAMPIONSHIP, seed, "The Champion");
        rec.setR3ScenarioSeed(String.valueOf(scenario.seed()));
        rec.setR3ScenarioTitle(scenario.title());
        rec.setR3ScenarioDesk(scenario.desk());
        return scenario;
    }

    private ChampionshipSnapshot toSnapshot(ChampionshipRecord rec, boolean newlyAwarded) {
        List<RoundSnapshot> rounds = List.of(
                new RoundSnapshot(1, "TIC_TAC_TOE", "Tic-Tac-Toe", "The Strategist", "PRECISION",
                        rec.getR1Status(), rec.getR1Outcome(), rec.getR1NativeResult(), rec.getR1Points()),
                new RoundSnapshot(2, "DOTS_AND_BOXES", "Dots & Boxes", "The Architect", "DEFENSIVE",
                        rec.getR2Status(), rec.getR2Outcome(), rec.getR2NativeResult(), rec.getR2Points()),
                new RoundSnapshot(3, "DESK_DUEL", "Pen Fight", "The Champion", "AGGRESSIVE",
                        rec.getR3Status(), rec.getR3Outcome(), rec.getR3NativeResult(), rec.getR3Points())
        );

        Long seed = null;
        if (rec.getR3ScenarioSeed() != null && !rec.getR3ScenarioSeed().isBlank()) {
            try {
                seed = Long.parseLong(rec.getR3ScenarioSeed().trim());
            } catch (NumberFormatException ignored) {}
        }
        PenFightScenario r3Scenario = PenFightScenarioGenerator.generate(
                PenFightScenario.Policy.CHAMPIONSHIP, seed, "The Champion");

        StoryReward reward = new StoryReward(
                "echo-fragment-01",
                "Echo Fragment – Fragment 01",
                "Echo Sense",
                "Future ability in The Veil: reveals subtle investigative hints when Kai gets stuck.",
                "Handwritten Note from Rewind Row",
                "Kai — Follow the echoes beyond the classroom floor into The Veil. "
                        + "Find The Archivist; they alone remember what shattered the Harmony Core.",
                rec.isEchoFragmentAwarded(),
                rec.getEchoFragmentAwardedAt()
        );

        return new ChampionshipSnapshot(
                rec.getDisplayName(),
                rec.getActiveRunId(),
                rec.getDifficulty(),
                rec.getCurrentRound(),
                rec.getTotalPoints(),
                MAX_TOTAL_POINTS,
                QUALIFY_THRESHOLD,
                rec.isRunCompleted(),
                rec.isQualified(),
                rec.isPerfectChampionUnlocked(),
                newlyAwarded,
                rounds,
                r3Scenario,
                reward
        );
    }
}
