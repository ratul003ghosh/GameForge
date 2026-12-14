package com.playverse.server.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * Persistent Grand Rewind Championship progression per player name.
 */
@Entity
@Table(name = "championship_records", uniqueConstraints = @UniqueConstraint(name = "uk_champ_player", columnNames = "nameKey"))
public class ChampionshipRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 32)
    private String nameKey;

    @Column(nullable = false, length = 32)
    private String displayName;

    @Column(length = 64)
    private String activeRunId;

    @Column(length = 16)
    private String difficulty = "NORMAL";

    private int currentRound = 1; // 1, 2, 3, or 4 (finished)

    // Round 1: Tic-Tac-Toe - The Strategist
    @Column(length = 16)
    private String r1Status = "AVAILABLE";
    @Column(length = 16)
    private String r1Outcome;
    @Column(length = 180)
    private String r1NativeResult;
    private int r1Points;

    // Round 2: Dots & Boxes - The Architect
    @Column(length = 16)
    private String r2Status = "LOCKED";
    @Column(length = 16)
    private String r2Outcome;
    @Column(length = 180)
    private String r2NativeResult;
    private int r2Points;

    // Round 3: Pen Fight - The Champion
    @Column(length = 16)
    private String r3Status = "LOCKED";
    @Column(length = 16)
    private String r3Outcome;
    @Column(length = 180)
    private String r3NativeResult;
    private int r3Points;
    @Column(length = 64)
    private String r3ScenarioSeed;
    @Column(length = 120)
    private String r3ScenarioTitle;
    @Column(length = 64)
    private String r3ScenarioDesk;

    private int totalPoints;
    private boolean runCompleted;
    private boolean qualified;

    // Lifetime / one-time rewards
    private boolean championshipEverCompleted;
    private boolean echoFragmentAwarded;
    private boolean perfectChampionUnlocked;
    private Instant echoFragmentAwardedAt;
    private Instant updatedAt;

    protected ChampionshipRecord() {
    }

    public ChampionshipRecord(String displayName) {
        this.displayName = displayName;
        this.nameKey = PlayerProfile.keyFor(displayName);
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getNameKey() { return nameKey; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getActiveRunId() { return activeRunId; }
    public void setActiveRunId(String activeRunId) { this.activeRunId = activeRunId; }
    public String getDifficulty() { return difficulty; }
    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }
    public int getCurrentRound() { return currentRound; }
    public void setCurrentRound(int currentRound) { this.currentRound = currentRound; }

    public String getR1Status() { return r1Status; }
    public void setR1Status(String r1Status) { this.r1Status = r1Status; }
    public String getR1Outcome() { return r1Outcome; }
    public void setR1Outcome(String r1Outcome) { this.r1Outcome = r1Outcome; }
    public String getR1NativeResult() { return r1NativeResult; }
    public void setR1NativeResult(String r1NativeResult) { this.r1NativeResult = r1NativeResult; }
    public int getR1Points() { return r1Points; }
    public void setR1Points(int r1Points) { this.r1Points = r1Points; }

    public String getR2Status() { return r2Status; }
    public void setR2Status(String r2Status) { this.r2Status = r2Status; }
    public String getR2Outcome() { return r2Outcome; }
    public void setR2Outcome(String r2Outcome) { this.r2Outcome = r2Outcome; }
    public String getR2NativeResult() { return r2NativeResult; }
    public void setR2NativeResult(String r2NativeResult) { this.r2NativeResult = r2NativeResult; }
    public int getR2Points() { return r2Points; }
    public void setR2Points(int r2Points) { this.r2Points = r2Points; }

    public String getR3Status() { return r3Status; }
    public void setR3Status(String r3Status) { this.r3Status = r3Status; }
    public String getR3Outcome() { return r3Outcome; }
    public void setR3Outcome(String r3Outcome) { this.r3Outcome = r3Outcome; }
    public String getR3NativeResult() { return r3NativeResult; }
    public void setR3NativeResult(String r3NativeResult) { this.r3NativeResult = r3NativeResult; }
    public int getR3Points() { return r3Points; }
    public void setR3Points(int r3Points) { this.r3Points = r3Points; }
    public String getR3ScenarioSeed() { return r3ScenarioSeed; }
    public void setR3ScenarioSeed(String r3ScenarioSeed) { this.r3ScenarioSeed = r3ScenarioSeed; }
    public String getR3ScenarioTitle() { return r3ScenarioTitle; }
    public void setR3ScenarioTitle(String r3ScenarioTitle) { this.r3ScenarioTitle = r3ScenarioTitle; }
    public String getR3ScenarioDesk() { return r3ScenarioDesk; }
    public void setR3ScenarioDesk(String r3ScenarioDesk) { this.r3ScenarioDesk = r3ScenarioDesk; }

    public int getTotalPoints() { return totalPoints; }
    public void setTotalPoints(int totalPoints) { this.totalPoints = totalPoints; }
    public boolean isRunCompleted() { return runCompleted; }
    public void setRunCompleted(boolean runCompleted) { this.runCompleted = runCompleted; }
    public boolean isQualified() { return qualified; }
    public void setQualified(boolean qualified) { this.qualified = qualified; }

    public boolean isChampionshipEverCompleted() { return championshipEverCompleted; }
    public void setChampionshipEverCompleted(boolean championshipEverCompleted) { this.championshipEverCompleted = championshipEverCompleted; }
    public boolean isEchoFragmentAwarded() { return echoFragmentAwarded; }
    public void setEchoFragmentAwarded(boolean echoFragmentAwarded) { this.echoFragmentAwarded = echoFragmentAwarded; }
    public boolean isPerfectChampionUnlocked() { return perfectChampionUnlocked; }
    public void setPerfectChampionUnlocked(boolean perfectChampionUnlocked) { this.perfectChampionUnlocked = perfectChampionUnlocked; }
    public Instant getEchoFragmentAwardedAt() { return echoFragmentAwardedAt; }
    public void setEchoFragmentAwardedAt(Instant echoFragmentAwardedAt) { this.echoFragmentAwardedAt = echoFragmentAwardedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
