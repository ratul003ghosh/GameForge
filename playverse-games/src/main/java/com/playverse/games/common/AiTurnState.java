package com.playverse.games.common;

/**
 * Explicit lifecycle states for an AI opponent's turn to prevent duplicate moves
 * and guarantee physics has settled before completing the turn.
 */
public enum AiTurnState {
    WAITING_FOR_TURN,
    ANALYZING,
    SELECTING_SHOT,
    EXECUTING_SHOT,
    WAITING_FOR_PHYSICS,
    TURN_COMPLETED
}
