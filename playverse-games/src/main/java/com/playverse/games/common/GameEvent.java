package com.playverse.games.common;

/**
 * Something that happened during a turn, shown to players as a short toast.
 *
 * @param kind     machine-readable tag, e.g. "box", "out", "line"
 * @param text     human-readable sentence
 * @param playerId who it is about, or null
 */
public record GameEvent(String kind, String text, String playerId) {
}
