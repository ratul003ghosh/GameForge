package com.playverse.api;

import java.util.List;
import java.util.Map;

/**
 * Immutable outcome of a completed minigame match or round.
 */
public record GameResult(
        List<String> winnerIds,
        Map<String, Integer> scores,
        String summary,
        boolean isDraw,
        long durationMs
) {
    public GameResult {
        winnerIds = winnerIds == null ? List.of() : List.copyOf(winnerIds);
        scores = scores == null ? Map.of() : Map.copyOf(scores);
    }

    public static GameResult draw(String summary, Map<String, Integer> scores) {
        return new GameResult(List.of(), scores, summary, true, 0);
    }

    public static GameResult win(List<String> winners, Map<String, Integer> scores, String summary) {
        return new GameResult(winners, scores, summary, false, 0);
    }
}
