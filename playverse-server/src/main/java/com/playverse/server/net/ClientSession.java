package com.playverse.server.net;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.protocol.Transport;

/**
 * The server's view of a connected player: their connection plus who they said they are and
 * which room they are in. Fields are volatile because they are written by network threads and
 * room threads and read by others.
 */
public final class ClientSession {

    private final ClientConnection connection;
    private final long connectedAt = System.currentTimeMillis();
    private volatile String name;
    private volatile String color;
    private volatile String roomCode;
    private volatile long lastSeen = System.currentTimeMillis();
    private volatile long lastChatAt;

    public ClientSession(ClientConnection connection) {
        this.connection = connection;
    }

    public String id() { return connection.id(); }
    public ClientConnection connection() { return connection; }
    public Transport transport() { return connection.transport(); }
    public boolean isIdentified() { return name != null; }

    public String name() { return name; }
    public String color() { return color; }
    public String roomCode() { return roomCode; }
    public long lastSeen() { return lastSeen; }
    public long connectedAt() { return connectedAt; }
    public long lastChatAt() { return lastChatAt; }

    public void identify(String name, String color) {
        this.name = name;
        this.color = color;
    }

    public void roomCode(String code) { this.roomCode = code; }
    public void touch() { this.lastSeen = System.currentTimeMillis(); }
    public void lastChatAt(long at) { this.lastChatAt = at; }

    public void send(ObjectNode message) {
        connection.send(message);
    }
}
