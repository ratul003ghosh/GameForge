package com.playverse.shared.protocol;

/** Constants both ends of the connection agree on. */
public final class Protocol {

    /** Default port of the TCP game server (the HTTP/WebSocket port is separate, 8080 by default). */
    public static final int DEFAULT_TCP_PORT = 5050;

    /** Longest line a TCP client may send. Longer lines are rejected to protect the server. */
    public static final int MAX_LINE_LENGTH = 8 * 1024;

    /** Longest chat message, in characters. */
    public static final int MAX_CHAT_LENGTH = 200;

    /** Longest player name, in characters. */
    public static final int MAX_NAME_LENGTH = 16;

    /** Room codes use letters that are hard to confuse with each other (no I, L, O). */
    public static final String ROOM_CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ";
    public static final int ROOM_CODE_LENGTH = 5;

    private Protocol() {
    }
}
