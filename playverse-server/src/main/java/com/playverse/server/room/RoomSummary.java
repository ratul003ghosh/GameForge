package com.playverse.server.room;

import com.playverse.shared.model.GameType;

/**
 * Read-only snapshot of a room for the REST API and the room list. A new snapshot is published
 * (through a volatile field) after every change, so other threads never see a half-updated room.
 */
public record RoomSummary(String code, GameType game, String gameName, RoomStatus status, String hostName,
                          int players, int humans, int maxPlayers, boolean isPublic, long lastActivity) {
}
