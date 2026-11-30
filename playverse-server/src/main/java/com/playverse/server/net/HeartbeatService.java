package com.playverse.server.net;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.protocol.MessageType;
import com.playverse.server.config.ArenaProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Every 10 seconds (on Spring's scheduler thread) pings every client and drops those that have
 * been silent for too long, e.g. a laptop that went to sleep without closing its socket.
 * Clients answer PING with PONG, and any message counts as a sign of life.
 */
@Component
public class HeartbeatService {

    private static final Logger log = LoggerFactory.getLogger(HeartbeatService.class);

    private final SessionRegistry sessions;
    private final long idleLimitMs;

    public HeartbeatService(SessionRegistry sessions, ArenaProperties properties) {
        this.sessions = sessions;
        this.idleLimitMs = properties.tcp().idleTimeoutSeconds() * 1000L;
    }

    @Scheduled(fixedRate = 10_000, initialDelay = 10_000)
    public void beat() {
        long now = System.currentTimeMillis();
        ObjectNode ping = Messages.of(MessageType.PING);
        ping.put("t", now);
        for (ClientSession session : sessions.all()) {
            if (now - session.lastSeen() > idleLimitMs) {
                log.info("Dropping silent {} client {}", session.transport(), session.name());
                session.connection().close("no heartbeat");
            } else {
                session.send(ping);
            }
        }
    }
}
