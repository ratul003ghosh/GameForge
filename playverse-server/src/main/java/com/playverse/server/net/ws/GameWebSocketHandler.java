package com.playverse.server.net.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.playverse.server.net.MessageRouter;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket endpoint for the browser client. Spring calls these methods on its own web
 * threads; we wrap each session and pass everything to the same MessageRouter the TCP server uses.
 */
@Component
public class GameWebSocketHandler extends TextWebSocketHandler {

    private final MessageRouter router;
    private final ObjectMapper mapper;
    private final Map<String, WebSocketConnection> connections = new ConcurrentHashMap<>();

    public GameWebSocketHandler(MessageRouter router, ObjectMapper mapper) {
        this.router = router;
        this.mapper = mapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        WebSocketConnection connection = new WebSocketConnection(session, mapper);
        connections.put(session.getId(), connection);
        router.onConnect(connection);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        WebSocketConnection connection = connections.get(session.getId());
        if (connection != null) {
            router.onMessage(connection, message.getPayload());
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        WebSocketConnection connection = connections.get(session.getId());
        if (connection != null) {
            connection.close("transport error");
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        WebSocketConnection connection = connections.remove(session.getId());
        if (connection != null) {
            router.onDisconnect(connection);
        }
    }

    public int connectionCount() {
        return connections.size();
    }
}
