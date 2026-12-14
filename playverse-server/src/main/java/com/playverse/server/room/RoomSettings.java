package com.playverse.server.room;

import com.playverse.shared.model.Difficulty;
import com.playverse.shared.model.GameType;

/** What the host picked for the next match. Only touched on the room's game-loop thread. */
public final class RoomSettings {

    private GameType game;
    private Difficulty difficulty;
    private int rounds;
    private boolean isPublic;
    private String mode = "classic";
    private String desk = "office";
    private int timer = 15;
    private String teams = "ffa";
    private String scenarioSeed;
    private String scenarioPolicy = "FREE_PLAY";
    private boolean autoScenario;
    private String opponentName;
    private String personality = "BALANCED";
    private int championshipRound;
    private String championshipRunId;

    public RoomSettings(GameType game, Difficulty difficulty, int rounds, boolean isPublic) {
        this.game = game;
        this.difficulty = difficulty;
        this.rounds = normaliseRounds(rounds);
        this.isPublic = isPublic;
    }

    public RoomSettings(GameType game, Difficulty difficulty, int rounds, boolean isPublic,
                        String mode, String desk, int timer, String teams) {
        this(game, difficulty, rounds, isPublic);
        if (mode != null && !mode.isBlank()) this.mode = mode.toLowerCase();
        if (desk != null && !desk.isBlank()) this.desk = desk.toLowerCase();
        this.timer = timer;
        if (teams != null && !teams.isBlank()) this.teams = teams.toLowerCase();
    }

    /** Only 1, 3 or 5 rounds are offered. */
    public static int normaliseRounds(int rounds) {
        if (rounds <= 1) return 1;
        if (rounds <= 3) return 3;
        return 5;
    }

    public GameType game() { return game; }
    public Difficulty difficulty() { return difficulty; }
    public int rounds() { return rounds; }
    public boolean isPublic() { return isPublic; }
    public String mode() { return mode; }
    public String desk() { return desk; }
    public int timer() { return timer; }
    public String teams() { return teams; }
    public String scenarioSeed() { return scenarioSeed; }
    public String scenarioPolicy() { return scenarioPolicy; }
    public boolean autoScenario() { return autoScenario; }
    public String opponentName() { return opponentName; }
    public String personality() { return personality; }
    public int championshipRound() { return championshipRound; }
    public String championshipRunId() { return championshipRunId; }

    public void game(GameType game) { this.game = game; }
    public void difficulty(Difficulty difficulty) { this.difficulty = difficulty; }
    public void rounds(int rounds) { this.rounds = normaliseRounds(rounds); }
    public void isPublic(boolean isPublic) { this.isPublic = isPublic; }
    public void mode(String mode) { if (mode != null && !mode.isBlank()) this.mode = mode.toLowerCase(); }
    public void desk(String desk) { if (desk != null && !desk.isBlank()) this.desk = desk.toLowerCase(); }
    public void timer(int timer) { this.timer = timer; }
    public void teams(String teams) { if (teams != null && !teams.isBlank()) this.teams = teams.toLowerCase(); }
    public void scenarioSeed(String scenarioSeed) { this.scenarioSeed = scenarioSeed; }
    public void scenarioPolicy(String scenarioPolicy) {
        if (scenarioPolicy != null && !scenarioPolicy.isBlank()) this.scenarioPolicy = scenarioPolicy;
    }
    public void autoScenario(boolean autoScenario) { this.autoScenario = autoScenario; }
    public void opponentName(String opponentName) { this.opponentName = opponentName; }
    public void personality(String personality) {
        if (personality != null && !personality.isBlank()) this.personality = personality;
    }
    public void championshipRound(int championshipRound) { this.championshipRound = championshipRound; }
    public void championshipRunId(String championshipRunId) { this.championshipRunId = championshipRunId; }
}
