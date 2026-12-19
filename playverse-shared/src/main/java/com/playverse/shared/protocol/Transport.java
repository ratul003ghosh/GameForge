package com.playverse.shared.protocol;

/** How a player is connected to the server. */
public enum Transport {
    /** Raw TCP socket (java.net.Socket), used by the desktop client. */
    TCP,
    /** WebSocket, used by the browser client. */
    WEBSOCKET,
    /** Computer player that lives inside the server. */
    BOT
}
