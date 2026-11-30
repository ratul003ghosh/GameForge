package com.playverse.server.net;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.protocol.Transport;

/**
 * One connected client, whatever the transport. Game code only talks to this interface,
 * which is what lets a browser player and a desktop player share the same room.
 * Implementations must be safe to call from any thread.
 */
public interface ClientConnection {

    /** Unique id; also used as the player's id. */
    String id();

    Transport transport();

    String remoteAddress();

    /** Queue a message for delivery. Never blocks the caller. */
    void send(ObjectNode message);

    /** Close the connection. Safe to call more than once. */
    void close(String reason);

    boolean isOpen();
}
