package com.playverse.server.net;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.protocol.MessageType;

/** Small helpers for building outgoing messages. */
public final class Messages {

    private static final JsonNodeFactory JSON = JsonNodeFactory.instance;

    private Messages() {
    }

    public static ObjectNode of(MessageType type) {
        ObjectNode node = JSON.objectNode();
        node.put("type", type.name());
        return node;
    }

    public static ObjectNode error(String code, String message) {
        ObjectNode node = of(MessageType.ERROR);
        node.put("code", code);
        node.put("message", message);
        return node;
    }

    public static ObjectNode event(String kind, String text, String playerId) {
        ObjectNode node = of(MessageType.EVENT);
        node.put("kind", kind);
        node.put("text", text);
        if (playerId != null) {
            node.put("playerId", playerId);
        }
        return node;
    }
}
