package com.playverse.games.common;

/**
 * Diagnostic snapshot of the AI's last decision for optional developer/debug inspection.
 */
public record AiDecisionDebug(
        String playerId,
        String difficulty,
        String personality,
        String target,
        int candidatesEvaluated,
        double selectedAngleDeg,
        int selectedPowerPct,
        double evaluationScore,
        boolean expectedKnockout,
        AiTurnState turnState
) {
}
