package com.playverse.server.persistence;

import com.playverse.shared.model.GameType;

import java.time.Instant;
import java.util.List;

/**
 * Immutable snapshot of a finished match, handed from a room thread to a database thread.
 * Being immutable is what makes this hand-over safe without locks.
 */
public record MatchSummary(GameType game, String roomCode, Instant startedAt, Instant finishedAt,
                           int rounds, List<Participant> participants) {

    public record Participant(String name, boolean bot, boolean winner) {
    }

    public MatchSummary {
        participants = List.copyOf(participants);
    }
}
