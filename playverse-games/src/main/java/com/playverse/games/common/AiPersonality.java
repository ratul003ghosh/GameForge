package com.playverse.games.common;

/**
 * Distinguishable AI opponent playing styles that modulate evaluation preferences
 * without replacing the core difficulty intelligence algorithm.
 */
public enum AiPersonality {
    BALANCED,
    AGGRESSIVE,
    DEFENSIVE,
    OPPORTUNISTIC,
    PRECISION;

    public static AiPersonality parse(String value, AiPersonality fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return AiPersonality.valueOf(value.trim().toUpperCase().replace('-', '_'));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
