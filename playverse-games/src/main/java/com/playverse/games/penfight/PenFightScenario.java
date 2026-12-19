package com.playverse.games.penfight;

import com.playverse.games.common.AiPersonality;

/**
 * Immutable, seed-reproducible scenario definition for a Pen Fight match.
 */
public record PenFightScenario(
        long seed,
        String scenarioId,
        String title,
        String description,
        String desk,
        String environment,
        String mode,
        Formation formation,
        String opponentName,
        AiPersonality personality,
        Policy policy
) {
    public enum Policy {
        CHAMPIONSHIP,
        FREE_PLAY;

        public static Policy parse(String raw, Policy fallback) {
            if (raw == null || raw.isBlank()) return fallback;
            try {
                return Policy.valueOf(raw.trim().toUpperCase().replace('-', '_'));
            } catch (IllegalArgumentException e) {
                return fallback;
            }
        }
    }

    public enum Formation {
        BALANCED_CIRCLE,
        CORNER_CLASH,
        PARALLEL_LINEUP,
        STAGGERED_DUEL,
        RING_FORMATION
    }
}
