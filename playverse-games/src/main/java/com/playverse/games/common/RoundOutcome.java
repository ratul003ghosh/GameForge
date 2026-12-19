package com.playverse.games.common;

import java.util.List;
import java.util.Map;

/**
 * Result of one finished round.
 *
 * @param winners player ids that won the round (empty for a draw, several for a shared win)
 * @param points  points each player earned this round (used by points-scored games)
 * @param summary one sentence describing the result
 */
public record RoundOutcome(List<String> winners, Map<String, Integer> points, String summary) {

    public RoundOutcome {
        winners = List.copyOf(winners);
        points = Map.copyOf(points);
    }

    public boolean isDraw() {
        return winners.isEmpty();
    }
}
