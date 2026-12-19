package com.playverse.server.net.ws;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.protocol.Transport;
import com.playverse.server.net.ClientConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;

/**
 * A browser client. Spring's ConcurrentWebSocketSessionDecorator makes sending thread-safe:
 * many room threads can send at once, messages are buffered per session, and a client that
 * can't keep up (buffer over 512 KB or a send stuck for 5 s) is disconnected.
 */
public class WebSocketConnection implements ClientConnection {

    private static final Logger log = LoggerFactory.getLogger(WebSocketConnection.class);

    private final WebSocketSession session;
    private final ObjectMapper mapper;

    public WebSocketConnection(WebSocketSession raw, ObjectMapper mapper) {
        this.session = new ConcurrentWebSocketSessionDecorator(raw, 5_000, 512 * 1024);
        this.mapper = mapper;
    }

    @Override
    public String id() {
        return session.getId();
    }

    @Override
    public Transport transport() {
        return Transport.WEBSOCKET;
    }

    @Override
    public String remoteAddress() {
        return session.getRemoteAddress() == null ? "?" : session.getRemoteAddress().toString();
    }

    @Override
    public void send(ObjectNode message) {
        if (!session.isOpen()) {
            return;
        }
        try {
            session.sendMessage(new TextMessage(mapper.writeValueAsString(message)));
        } catch (JsonProcessingException e) {
            log.error("Could not encode message", e);
        } catch (IOException | IllegalStateException e) {
            log.debug("Send to {} failed: {}", remoteAddress(), e.getMessage());
        }
    }

    @Override
    public void close(String reason) {
        try {
            session.close(CloseStatus.GOING_AWAY.withReason(reason));
        } catch (IOException ignored) {
            // already closed
        }
    }

    @Override
    public boolean isOpen() {
        return session.isOpen();
    }
}
