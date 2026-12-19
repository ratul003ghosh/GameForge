package com.playverse.games.common;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.model.Difficulty;
import com.playverse.shared.model.GameType;

import java.util.List;
import java.util.Random;

/**
 * One round of a game.
 */
public interface GameRound {

    GameType type();

    /** Seat order of this round. */
    List<String> players();

    /** Whose turn it is, or null once the round is over. */
    String currentPlayer();

    boolean isOver();

    /** Result of the round; only valid when {@link #isOver()} is true. */
    RoundOutcome outcome();

    /**
     * Play a move for the given player.
     *
     * @throws IllegalMoveException if it is not their turn or the move breaks the
     *                              rules
     */
    void apply(String playerId, Move move);

    /** What happens when the current player runs out of time. */
    void onTimeout();

    /**
     * Choose a move for the current player. Called on a copy, on an AI worker
     * thread,
     * so it may take a while without blocking the game.
     */
    Move chooseBotMove(Difficulty difficulty, Random random);

    /** Deep copy, so a bot can think without touching the live round. */
    GameRound copy();

    /**
     * Points each player has scored so far in this round (shown on the scoreboard).
     */
    default java.util.Map<String, Integer> livePoints() {
        return java.util.Map.of();
    }

    /** Events produced by the last move; the list is cleared by this call. */
    List<GameEvent> drainEvents();

    /**
     * Board state for one viewer. Games with hidden information (Bingo cards) show
     * each player
     * only what they are allowed to see.
     */
    ObjectNode view(String viewerId);
}
