package com.playverse.server.room;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.protocol.Transport;
import com.playverse.server.net.ClientSession;

/**
 * A seat in a room: a connected person or a computer player.
 * If a person leaves mid-match, a bot takes over their seat so the game can continue.
 * Only touched on the room's game-loop thread.
 */
public final class RoomPlayer {

    private final String id;
    private final String name;
    private final String color;
    private ClientSession session;
    private Transport transport;
    private boolean replacedByBot;

    private RoomPlayer(String id, String name, String color, ClientSession session, Transport transport) {
        this.id = id;
        this.name = name;
        this.color = color;
        this.session = session;
        this.transport = transport;
    }

    public static RoomPlayer human(ClientSession session, String color) {
        return new RoomPlayer(session.id(), session.name(), color, session, session.transport());
    }

    public static RoomPlayer bot(String id, String name, String color) {
        return new RoomPlayer(id, name, color, null, Transport.BOT);
    }

    /** The person left during a match: a bot plays out their seat. */
    public void handOverToBot() {
        session = null;
        replacedByBot = true;
    }

    public boolean isBotControlled() {
        return session == null;
    }

    public boolean isHuman() {
        return transport != Transport.BOT;
    }

    public boolean isConnectedHuman() {
        return session != null;
    }

    public void send(ObjectNode message) {
        if (session != null) {
            session.send(message);
        }
    }

    public String id() { return id; }
    public String name() { return name; }
    public String color() { return color; }
    public ClientSession session() { return session; }
    public Transport transport() { return transport; }
    public boolean replacedByBot() { return replacedByBot; }

    public void writeTo(ObjectNode node) {
        node.put("id", id);
        node.put("name", name);
        node.put("color", color);
        node.put("bot", transport == Transport.BOT);
        node.put("transport", transport.name());
        node.put("connected", session != null || transport == Transport.BOT);
        node.put("replacedByBot", replacedByBot);
    }
}
