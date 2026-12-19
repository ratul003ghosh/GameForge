package com.playverse.desktop.ui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.protocol.MessageType;
import com.playverse.desktop.net.ServerConnection;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.util.concurrent.ExecutionException;

/**
 * The desktop client window. It switches between four screens (connect, home, lobby, game)
 * and routes every server message to the screen that needs it. All of this runs on the Swing
 * event thread; network I/O happens in {@link ServerConnection}'s own threads.
 */
public class MainWindow extends JFrame {

    private final CardLayout cards = new CardLayout();
    private final JPanel deck = new JPanel(cards);
    private final JLabel status = new JLabel(" ");
    private final Timer statusTimer = new Timer(4000, e -> clearStatus());

    final ConnectPanel connectPanel;
    final HomePanel homePanel;
    final LobbyPanel lobbyPanel;
    final GamePanel gamePanel;
    final ChatPanel chatPanel;

    private ServerConnection connection;
    private JsonNode me;
    private JsonNode room;
    private JsonNode over;
    private String pendingJoin;

    public MainWindow(String host, int port) {
        super("PlayVerse");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(980, 700));
        setSize(1180, 820);
        setLocationByPlatform(true);

        chatPanel = new ChatPanel(text -> {
            ObjectNode msg = ServerConnection.message(MessageType.CHAT);
            msg.put("text", text);
            send(msg);
        });
        connectPanel = new ConnectPanel(this, host, port);
        homePanel = new HomePanel(this);
        lobbyPanel = new LobbyPanel(this);
        gamePanel = new GamePanel(this);

        deck.add(connectPanel, "connect");
        deck.add(homePanel, "home");
        deck.add(lobbyPanel, "lobby");
        deck.add(gamePanel, "game");

        status.setOpaque(true);
        status.setFont(Theme.font(Font.BOLD, 13));
        status.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        clearStatus();
        statusTimer.setRepeats(false);

        JPanel root = new JPanel(new BorderLayout());
        root.add(deck, BorderLayout.CENTER);
        root.add(status, BorderLayout.SOUTH);
        setContentPane(root);
        show("connect");
    }

    // ------------------------------------------------------------------ connection

    /** Connect straight away (used when a name is given on the command line). */
    public void autoConnect(String host, int port, String name, String joinCode) {
        connect(host, port, name, Theme.INKS[2], joinCode);
    }

    /** Connects on a background thread so the window stays responsive. */
    void connect(String host, int port, String name, String color, String joinCode) {
        connectPanel.setBusy(true);
        pendingJoin = joinCode;
        ServerConnection conn = new ServerConnection(this::onMessage, this::onClosed);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                conn.connect(host, port);
                return null;
            }

            @Override
            protected void done() {
                connectPanel.setBusy(false);
                try {
                    get();
                    connection = conn;
                    ObjectNode hello = ServerConnection.message(MessageType.HELLO);
                    hello.put("name", name);
                    hello.put("color", color);
                    send(hello);
                } catch (InterruptedException | ExecutionException e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    connectPanel.showError("Couldn't reach " + host + ":" + port + ". Is the server running? (" + cause.getMessage() + ")");
                }
            }
        }.execute();
    }

    private void onClosed(String reason) {
        connection = null;
        room = null;
        me = null;
        gamePanel.hideMatchOver();
        show("connect");
        connectPanel.showError(reason);
    }

    public void send(ObjectNode message) {
        if (connection != null) {
            connection.send(message);
        }
    }

    public void send(MessageType type) {
        send(ServerConnection.message(type));
    }

    // ------------------------------------------------------------------ routing

    private void onMessage(JsonNode msg) {
        MessageType type;
        try {
            type = MessageType.valueOf(msg.path("type").asText());
        } catch (IllegalArgumentException e) {
            return;
        }
        switch (type) {
            case WELCOME -> {
                me = msg;
                setTitle("PlayVerse: " + msg.path("name").asText());
                show("home");
                homePanel.refreshRooms();
                if (pendingJoin != null && !pendingJoin.isBlank()) {
                    ObjectNode join = ServerConnection.message(MessageType.JOIN_ROOM);
                    join.put("code", pendingJoin);
                    pendingJoin = null;
                    send(join);
                }
            }
            case ROOM_LIST -> homePanel.setRooms(msg.path("rooms"));
            case ROOM -> onRoom(msg.path("room"));
            case STATE -> {
                if (!"game".equals(currentCard)) {
                    show("game");
                }
                gamePanel.render(msg.path("state"));
            }
            case FRAME -> gamePanel.frame(msg.path("bodies"));
            case EVENT -> {
                chatPanel.addEvent(msg.path("text").asText());
                flash(msg.path("text").asText(), false);
            }
            case CHAT_MESSAGE -> {
                if (msg.path("system").asBoolean()) {
                    chatPanel.addSystem(msg.path("text").asText());
                } else {
                    chatPanel.addChat(msg.path("name").asText(), msg.path("color").asText(), msg.path("text").asText());
                }
            }
            case MATCH_OVER -> {
                over = msg;
                gamePanel.showMatchOver(msg, isHost());
            }
            case LEFT_ROOM -> {
                if (room != null && msg.hasNonNull("code") && !msg.path("code").asText().equals(room.path("code").asText())) {
                    return;
                }
                room = null;
                over = null;
                gamePanel.hideMatchOver();
                show("home");
                homePanel.refreshRooms();
            }
            case ERROR -> flash(msg.path("message").asText(), true);
            default -> {
                // PING is answered by the reader thread; other types are not sent to clients.
            }
        }
    }

    private void onRoom(JsonNode newRoom) {
        boolean firstTime = room == null || !room.path("code").asText().equals(newRoom.path("code").asText());
        room = newRoom;
        if (firstTime) {
            chatPanel.clear();
            chatPanel.addSystem("You're in room " + newRoom.path("code").asText() + ".");
        }
        switch (newRoom.path("status").asText()) {
            case "LOBBY" -> {
                over = null;
                gamePanel.hideMatchOver();
                lobbyPanel.render(newRoom, myId());
                show("lobby");
            }
            case "PLAYING" -> {
                gamePanel.hideMatchOver();
                show("game");
            }
            case "FINISHED" -> {
                if (over != null) {
                    gamePanel.showMatchOver(over, isHost());
                }
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private String currentCard = "connect";

    void show(String card) {
        currentCard = card;
        if (card.equals("lobby")) {
            lobbyPanel.attachChat(chatPanel);
        } else if (card.equals("game")) {
            gamePanel.attachChat(chatPanel);
        }
        cards.show(deck, card);
        if (card.equals("home")) {
            homePanel.startAutoRefresh();
        } else {
            homePanel.stopAutoRefresh();
        }
    }

    void flash(String text, boolean error) {
        status.setText(text);
        status.setBackground(error ? Theme.RED : Theme.CARD_2);
        status.setForeground(Color.WHITE);
        statusTimer.restart();
    }

    private void clearStatus() {
        status.setText(" ");
        status.setBackground(Theme.NIGHT);
    }

    String myId() {
        return me == null ? null : me.path("playerId").asText();
    }

    boolean isHost() {
        return room != null && me != null && room.path("hostId").asText().equals(myId());
    }

    JsonNode room() {
        return room;
    }
}
