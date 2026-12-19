package com.playverse.api;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Configuration parameters provided to a game instance when starting.
 */
public class GameConfig {
    private final String difficulty;
    private final int rounds;
    private final int turnTimerSeconds;
    private final String gameMode;
    private final String desk;
    private final String teams;
    private final Map<String, Object> options;

    public GameConfig(String difficulty, int rounds, int turnTimerSeconds, String gameMode, String desk, String teams, Map<String, Object> options) {
        this.difficulty = difficulty != null ? difficulty : "NORMAL";
        this.rounds = Math.max(1, rounds);
        this.turnTimerSeconds = turnTimerSeconds;
        this.gameMode = gameMode != null ? gameMode : "classic";
        this.desk = desk != null ? desk : "office";
        this.teams = teams != null ? teams : "ffa";
        this.options = options != null ? new HashMap<>(options) : new HashMap<>();
    }

    public static GameConfig defaults() {
        return new GameConfig("NORMAL", 3, 15, "classic", "office", "ffa", Map.of());
    }

    public String difficulty() { return difficulty; }
    public int rounds() { return rounds; }
    public int turnTimerSeconds() { return turnTimerSeconds; }
    public String gameMode() { return gameMode; }
    public String desk() { return desk; }
    public String teams() { return teams; }
    public Map<String, Object> options() { return Collections.unmodifiableMap(options); }

    @SuppressWarnings("unchecked")
    public <T> T getOption(String key, T fallback) {
        Object val = options.get(key);
        return val != null ? (T) val : fallback;
    }
}
