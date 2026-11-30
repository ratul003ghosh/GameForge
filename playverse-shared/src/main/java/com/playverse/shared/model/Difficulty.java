package com.playverse.shared.model;

/**
 * Standard difficulty tiers.
 */
public enum Difficulty {
    EASY,
    NORMAL,
    HARD;

    public static Difficulty fromString(String val) {
        return parse(val, NORMAL);
    }

    public static Difficulty parse(String val, Difficulty fallback) {
        if (val == null)
            return fallback;
        try {
            return Difficulty.valueOf(val.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
