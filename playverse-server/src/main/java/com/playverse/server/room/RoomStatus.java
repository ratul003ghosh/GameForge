package com.playverse.server.room;

public enum RoomStatus {
    /** Waiting for players; the host can change settings. */
    LOBBY,
    /** A match is running. */
    PLAYING,
    /** The match ended; the host can start a rematch or go back to the lobby. */
    FINISHED
}
