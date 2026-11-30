package com.playverse.server.net;

import com.playverse.shared.protocol.Transport;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Every connected client, across all transports. Thread-safe. */
@Component
public class SessionRegistry {

    private final Map<String, ClientSession> sessions = new ConcurrentHashMap<>();

    public ClientSession register(ClientConnection connection) {
        ClientSession session = new ClientSession(connection);
        sessions.put(connection.id(), session);
        return session;
    }

    public ClientSession get(String id) {
        return sessions.get(id);
    }

    public ClientSession remove(String id) {
        return sessions.remove(id);
    }

    public Collection<ClientSession> all() {
        return sessions.values();
    }

    public long count(Transport transport) {
        return sessions.values().stream().filter(s -> s.transport() == transport).count();
    }
}
