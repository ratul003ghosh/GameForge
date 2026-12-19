package com.playverse.desktop.ui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.model.Difficulty;
import com.playverse.shared.model.GameType;
import com.playverse.shared.protocol.MessageType;
import com.playverse.desktop.net.ServerConnection;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;

/**
 * Waiting room: who is here, which game, and (for the host) the start button.
 */
class LobbyPanel extends JPanel {

    private final MainWindow window;
    private final JLabel code = new JLabel("-----");
    private final JPanel seats = new JPanel();
    private final JComboBox<GameType> gameBox = new JComboBox<>(new java.util.Vector<>(GameType.values()));
    private final JComboBox<Difficulty> levelBox = new JComboBox<>(Difficulty.values());
    private final JComboBox<Integer> roundsBox = new JComboBox<>(new Integer[] { 1, 3, 5 });
    private final JCheckBox publicBox = new JCheckBox("List this room for others to join");
    private final JButton addBot = Theme.button("Add a bot");
    private final JButton start = Theme.primary("Start match");
    private final JLabel hint = Theme.muted(" ");
    private final JPanel chatSlot = new JPanel(new BorderLayout());
    private final JPanel players;
    private boolean updating;

    LobbyPanel(MainWindow window) {
        super(new BorderLayout(18, 18));
        this.window = window;
        setBorder(BorderFactory.createEmptyBorder(22, 26, 22, 26));

        JPanel main = new JPanel();
        main.setOpaque(false);
        main.setLayout(new BoxLayout(main, BoxLayout.Y_AXIS));

        // Room code banner
        JPanel banner = new JPanel(new BorderLayout(16, 0));
        banner.setBackground(Theme.CARD_2);
        banner.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        JPanel codeBox = new JPanel();
        codeBox.setOpaque(false);
        codeBox.setLayout(new BoxLayout(codeBox, BoxLayout.Y_AXIS));
        JLabel roomLabel = new JLabel("Room code");
        roomLabel.setForeground(new Color(0xC4CEE2));
        code.setFont(Theme.font(Font.BOLD, 40));
        code.setForeground(Theme.SUN);
        JLabel share = new JLabel("Friends type this code on the web page or in the desktop app.");
        share.setForeground(new Color(0xC4CEE2));
        codeBox.add(roomLabel);
        codeBox.add(code);
        codeBox.add(share);
        banner.add(codeBox, BorderLayout.CENTER);
        JButton leave = Theme.button("Leave room");
        leave.addActionListener(e -> window.send(MessageType.LEAVE_ROOM));
        JPanel leaveBox = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        leaveBox.setOpaque(false);
        leaveBox.add(leave);
        banner.add(leaveBox, BorderLayout.EAST);
        banner.setMaximumSize(new Dimension(Integer.MAX_VALUE, 140));
        main.add(left(banner));
        main.add(Box.createVerticalStrut(16));

        // Players
        players = Theme.card(new JPanel(new BorderLayout(0, 8)));
        JPanel playersHead = new JPanel(new BorderLayout());
        playersHead.setOpaque(false);
        playersHead.add(Theme.title("Players", 16), BorderLayout.WEST);
        addBot.addActionListener(e -> window.send(MessageType.ADD_BOT));
        playersHead.add(addBot, BorderLayout.EAST);
        players.add(playersHead, BorderLayout.NORTH);
        seats.setOpaque(false);
        seats.setLayout(new BoxLayout(seats, BoxLayout.Y_AXIS));
        players.add(seats, BorderLayout.CENTER);
        main.add(left(Theme.compact(players)));
        main.add(Box.createVerticalStrut(16));

        // Settings
        JPanel settings = Theme.card(new JPanel(new BorderLayout(0, 12)));
        settings.add(Theme.title("Match settings", 16), BorderLayout.NORTH);
        JPanel grid = new JPanel(new GridLayout(0, 2, 12, 8));
        grid.setOpaque(false);
        gameBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel,
                    boolean focus) {
                return super.getListCellRendererComponent(list, ((GameType) value).displayName(), index, sel, focus);
            }
        });
        levelBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel,
                    boolean focus) {
                return super.getListCellRendererComponent(list, Theme.nice(value), index, sel, focus);
            }
        });
        grid.add(label("Game"));
        grid.add(gameBox);
        grid.add(label("Bot level"));
        grid.add(levelBox);
        grid.add(label("Rounds"));
        grid.add(roundsBox);
        grid.add(new JLabel());
        publicBox.setOpaque(false);
        grid.add(publicBox);
        settings.add(grid, BorderLayout.CENTER);
        JPanel startRow = new JPanel(new BorderLayout(12, 0));
        startRow.setOpaque(false);
        startRow.add(hint, BorderLayout.CENTER);
        start.addActionListener(e -> window.send(MessageType.START_MATCH));
        startRow.add(start, BorderLayout.EAST);
        settings.add(startRow, BorderLayout.SOUTH);
        main.add(left(Theme.compact(settings)));
        main.add(Box.createVerticalGlue());

        gameBox.addActionListener(e -> sendSetting("game", ((GameType) gameBox.getSelectedItem()).name()));
        levelBox.addActionListener(e -> sendSetting("difficulty", ((Difficulty) levelBox.getSelectedItem()).name()));
        roundsBox.addActionListener(e -> {
            if (!updating) {
                ObjectNode msg = ServerConnection.message(MessageType.ROOM_SETTINGS);
                msg.put("rounds", (Integer) roundsBox.getSelectedItem());
                window.send(msg);
            }
        });
        publicBox.addActionListener(e -> {
            if (!updating) {
                ObjectNode msg = ServerConnection.message(MessageType.ROOM_SETTINGS);
                msg.put("isPublic", publicBox.isSelected());
                window.send(msg);
            }
        });

        chatSlot.setOpaque(false);
        chatSlot.setPreferredSize(new Dimension(320, 400));
        add(main, BorderLayout.CENTER);
        add(chatSlot, BorderLayout.EAST);
    }

    private void sendSetting(String key, String value) {
        if (updating)
            return;
        ObjectNode msg = ServerConnection.message(MessageType.ROOM_SETTINGS);
        msg.put(key, value);
        window.send(msg);
    }

    void attachChat(ChatPanel chat) {
        chatSlot.add(chat, BorderLayout.CENTER);
        chatSlot.revalidate();
    }

    void render(JsonNode room, String me) {
        updating = true;
        boolean host = room.path("hostId").asText().equals(me);
        code.setText(room.path("code").asText());

        seats.removeAll();
        for (JsonNode p : room.path("players")) {
            JPanel row = new JPanel(new BorderLayout(10, 0));
            row.setOpaque(false);
            row.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));
            JLabel name = new JLabel(p.path("name").asText() + (p.path("id").asText().equals(me) ? "  (you)" : ""));
            name.setFont(Theme.font(Font.BOLD, 14));
            name.setIcon(new InkDot(Theme.color(p.path("color").asText())));
            name.setIconTextGap(10);
            row.add(name, BorderLayout.CENTER);
            String transport = switch (p.path("transport").asText()) {
                case "TCP" -> "Desktop app";
                case "BOT" -> "Bot";
                default -> "Browser";
            };
            String tag = (p.path("id").asText().equals(room.path("hostId").asText()) ? "Host, " : "") + transport;
            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            right.setOpaque(false);
            right.add(Theme.muted(tag));
            if (host && !p.path("id").asText().equals(me)) {
                JButton remove = Theme.button("Remove");
                remove.addActionListener(e -> {
                    ObjectNode msg = ServerConnection.message(MessageType.REMOVE_PLAYER);
                    msg.put("playerId", p.path("id").asText());
                    window.send(msg);
                });
                right.add(remove);
            }
            row.add(right, BorderLayout.EAST);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            seats.add(row);
        }
        Theme.compact(players);
        players.revalidate();
        players.repaint();

        JsonNode s = room.path("settings");
        GameType game = GameType.parse(s.path("game").asText());
        gameBox.setSelectedItem(game);
        levelBox.setSelectedItem(Difficulty.parse(s.path("difficulty").asText(), Difficulty.NORMAL));
        roundsBox.setSelectedItem(s.path("rounds").asInt(3));
        publicBox.setSelected(s.path("isPublic").asBoolean());
        for (JComponent c : new JComponent[] { gameBox, levelBox, roundsBox, publicBox }) {
            c.setEnabled(host);
        }
        addBot.setVisible(host);
        start.setVisible(host);

        int count = room.path("players").size();
        boolean ok = count >= game.minPlayers() && count <= game.maxPlayers();
        start.setEnabled(ok);
        String need = game.minPlayers() == game.maxPlayers() ? String.valueOf(game.minPlayers())
                : game.minPlayers() + " to " + game.maxPlayers();
        hint.setText(!host ? "Waiting for the host to start the match."
                : ok ? game.displayName() + " with " + count + " players. Ready when you are."
                        : game.displayName() + " needs " + need + " players. This room has " + count + ".");
        updating = false;
    }

    private static JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(Font.BOLD, 13));
        l.setForeground(Theme.TEXT_2);
        return l;
    }

    private static <T extends JComponent> T left(T c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }

    /** Small filled circle in a player's ink colour. */
    static final class InkDot implements javax.swing.Icon {
        private final Color color;

        InkDot(Color color) {
            this.color = color;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.fillOval(x, y, 14, 14);
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return 14;
        }

        @Override
        public int getIconHeight() {
            return 14;
        }
    }
}
