package com.playverse.server.net;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.model.Difficulty;
import com.playverse.shared.model.GameType;
import com.playverse.shared.protocol.MessageType;
import com.playverse.shared.protocol.Protocol;
import com.playverse.server.config.ArenaProperties;
import com.playverse.server.room.BotRoster;
import com.playverse.server.room.GameRoom;
import com.playverse.server.room.RoomManager;
import com.playverse.server.room.RoomSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Entry point for every message from every client. Both transports (TCP and WebSocket) call
 * these three methods from their own threads, so this class keeps no mutable state of its own.
 * Room-level work is handed to the room's game loop.
 */
@Component
public class MessageRouter {

    private static final Logger log = LoggerFactory.getLogger(MessageRouter.class);

    private final SessionRegistry sessions;
    private final RoomManager rooms;
    private final ObjectMapper mapper;
    private final ArenaProperties properties;

    public MessageRouter(SessionRegistry sessions, RoomManager rooms, ObjectMapper mapper, ArenaProperties properties) {
        this.sessions = sessions;
        this.rooms = rooms;
        this.mapper = mapper;
        this.properties = properties;
    }

    public void onConnect(ClientConnection connection) {
        sessions.register(connection);
        log.info("{} client connected from {} ({} on {})", connection.transport(), connection.remoteAddress(),
                connection.id(), Thread.currentThread().getName());
    }

    public void onDisconnect(ClientConnection connection) {
        ClientSession session = sessions.remove(connection.id());
        if (session != null) {
            rooms.disconnected(session);
            log.info("{} client {} disconnected", connection.transport(), session.name() == null ? connection.id() : session.name());
        }
    }

    public void onMessage(ClientConnection connection, String raw) {
        ClientSession session = sessions.get(connection.id());
        if (session == null) {
            return;
        }
        session.touch();
        JsonNode msg;
        MessageType type;
        try {
            msg = mapper.readTree(raw);
            type = MessageType.valueOf(msg.path("type").asText(""));
        } catch (JsonProcessingException | IllegalArgumentException e) {
            session.send(Messages.error("BAD_MESSAGE", "Messages must be JSON with a known \"type\""));
            return;
        }
        try {
            route(session, type, msg);
        } catch (IllegalArgumentException e) {
            session.send(Messages.error("BAD_REQUEST", e.getMessage()));
        } catch (RuntimeException e) {
            log.error("Failed to handle {} from {}", type, session.id(), e);
            session.send(Messages.error("SERVER_ERROR", "Something went wrong on the server"));
        }
    }

    private void route(ClientSession session, MessageType type, JsonNode msg) {
        if (type == MessageType.PONG) {
            return;
        }
        if (type == MessageType.HELLO) {
            hello(session, msg);
            return;
        }
        if (!session.isIdentified()) {
            session.send(Messages.error("SAY_HELLO", "Send HELLO with your name first"));
            return;
        }
        switch (type) {
            case LIST_ROOMS -> session.send(roomList());
            case CREATE_ROOM -> rooms.createWithSettings(session, buildSettings(msg, msg.path("isPublic").asBoolean(true)),
                    msg.path("bots").asInt(0), false);
            case QUICK_PLAY -> rooms.createWithSettings(session, buildSettings(msg, false),
                    Math.max(1, msg.path("bots").asInt(1)), true);
            case JOIN_ROOM -> rooms.join(session, msg.path("code").asText(""));
            case LEAVE_ROOM -> rooms.leaveCurrent(session);
            default -> inRoom(session, type, msg);
        }
    }

    /** Messages that only make sense inside a room are forwarded to that room's game loop. */
    private void inRoom(ClientSession session, MessageType type, JsonNode msg) {
        GameRoom room = rooms.roomOf(session);
        if (room == null) {
            session.send(Messages.error("NOT_IN_ROOM", "Join or create a room first"));
            return;
        }
        switch (type) {
            case ROOM_SETTINGS -> room.changeSettings(session, msg);
            case ADD_BOT -> room.addBot(session);
            case REMOVE_PLAYER -> room.removePlayer(session, msg.path("playerId").asText(""));
            case START_MATCH -> room.start(session);
            case REMATCH -> room.rematch(session);
            case BACK_TO_LOBBY -> room.backToLobby(session);
            case MOVE -> room.move(session, msg.get("move"));
            case FLICK -> room.flick(session, msg);
            case PAUSE -> room.pause(session);
            case RESUME -> room.resume(session);
            case CHAT -> room.chat(session, msg.path("text").asText(""));
            default -> session.send(Messages.error("BAD_MESSAGE", type + " can't be sent by a client"));
        }
    }

    private void hello(ClientSession session, JsonNode msg) {
        String name = msg.path("name").asText("").replaceAll("[\\p{Cntrl}<>]", "").strip();
        if (name.isEmpty()) {
            name = "Player " + session.id().substring(0, 4);
        }
        if (name.length() > Protocol.MAX_NAME_LENGTH) {
            name = name.substring(0, Protocol.MAX_NAME_LENGTH).strip();
        }
        session.identify(name, BotRoster.sanitiseColor(msg.path("color").asText(null)));
        ObjectNode welcome = Messages.of(MessageType.WELCOME);
        welcome.put("playerId", session.id());
        welcome.put("name", session.name());
        welcome.put("color", session.color());
        welcome.put("transport", session.transport().name());
        welcome.put("tcpPort", properties.tcp().port());
        ArrayNode inks = welcome.putArray("inks");
        BotRoster.INKS.forEach(inks::add);
        session.send(welcome);
    }

    private ObjectNode roomList() {
        ObjectNode message = Messages.of(MessageType.ROOM_LIST);
        ArrayNode list = message.putArray("rooms");
        for (RoomSummary room : rooms.publicRooms()) {
            ObjectNode node = list.addObject();
            node.put("code", room.code());
            node.put("game", room.game().name());
            node.put("gameName", room.gameName());
            node.put("host", room.hostName());
            node.put("players", room.players());
            node.put("maxPlayers", room.maxPlayers());
        }
        return message;
    }

    private static com.playverse.server.room.RoomSettings buildSettings(JsonNode msg, boolean isPublic) {
        com.playverse.server.room.RoomSettings settings = new com.playverse.server.room.RoomSettings(
                game(msg),
                difficulty(msg),
                msg.path("rounds").asInt(3),
                isPublic,
                msg.path("mode").asText("classic"),
                msg.path("desk").asText("office"),
                msg.path("timer").asInt(15),
                msg.path("teams").asText("ffa")
        );
        if (msg.hasNonNull("scenarioSeed")) settings.scenarioSeed(msg.get("scenarioSeed").asText());
        if (msg.hasNonNull("scenarioPolicy")) settings.scenarioPolicy(msg.get("scenarioPolicy").asText());
        if (msg.hasNonNull("autoScenario")) settings.autoScenario(msg.get("autoScenario").asBoolean());
        if (msg.hasNonNull("opponentName")) settings.opponentName(msg.get("opponentName").asText());
        if (msg.hasNonNull("personality")) settings.personality(msg.get("personality").asText());
        if (msg.hasNonNull("championshipRound")) settings.championshipRound(msg.get("championshipRound").asInt(0));
        if (msg.hasNonNull("championshipRunId")) settings.championshipRunId(msg.get("championshipRunId").asText());
        return settings;
    }

    private static GameType game(JsonNode msg) {
        String value = msg.path("game").asText("TIC_TAC_TOE");
        try {
            return GameType.parse(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("There's no game called " + value);
        }
    }

    private static Difficulty difficulty(JsonNode msg) {
        return Difficulty.parse(msg.path("difficulty").asText(null), Difficulty.NORMAL);
    }
}
