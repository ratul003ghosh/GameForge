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
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/** Pick a game and play bots, open a room, or join one. */
class HomePanel extends JPanel {

    private final MainWindow window;
    private final JComboBox<GameType> gameBox = new JComboBox<>(new java.util.Vector<>(GameType.values()));
    private final JSpinner botSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 1, 1));
    private final JComboBox<Difficulty> levelBox = new JComboBox<>(Difficulty.values());
    private final JComboBox<Integer> roundsBox = new JComboBox<>(new Integer[]{1, 3, 5});
    private final JLabel summary = Theme.muted(" ");
    private final JTextField codeField = new JTextField(6);
    private final DefaultListModel<JsonNode> rooms = new DefaultListModel<>();
    private final JList<JsonNode> roomList = new JList<>(rooms);
    private final Timer refresher = new Timer(4000, e -> refreshRooms());

    HomePanel(MainWindow window) {
        super(new BorderLayout(20, 20));
        this.window = window;
        setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));

        JPanel main = new JPanel();
        main.setOpaque(false);
        main.setLayout(new BoxLayout(main, BoxLayout.Y_AXIS));
        main.add(left(Theme.title("Pick a game", 26)));
        main.add(Box.createVerticalStrut(4));
        main.add(left(Theme.muted("Play the bots now, or open a room and share the code with friends on the web or desktop.")));
        main.add(Box.createVerticalStrut(18));

        JPanel form = Theme.card(new JPanel(new GridLayout(0, 2, 14, 10)));
        gameBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                GameType g = (GameType) value;
                String players = g.minPlayers() == g.maxPlayers() ? g.minPlayers() + " players"
                        : g.minPlayers() + " to " + g.maxPlayers() + " players";
                return super.getListCellRendererComponent(list, g.displayName() + "   (" + players + ")", index, selected, focus);
            }
        });
        levelBox.setSelectedItem(Difficulty.NORMAL);
        levelBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                return super.getListCellRendererComponent(list, Theme.nice(value), index, selected, focus);
            }
        });
        roundsBox.setSelectedItem(3);
        gameBox.addActionListener(e -> onGameChanged());
        form.add(label("Game"));
        form.add(gameBox);
        form.add(label("Bots"));
        form.add(botSpinner);
        form.add(label("Bot level"));
        form.add(levelBox);
        form.add(label("Rounds"));
        form.add(roundsBox);
        form.setMaximumSize(new Dimension(560, 220));
        main.add(left(form));
        main.add(Box.createVerticalStrut(10));
        main.add(left(summary));
        main.add(Box.createVerticalStrut(16));

        JButton quick = Theme.primary("Play against bots");
        quick.addActionListener(e -> sendCreate(MessageType.QUICK_PLAY));
        JButton create = Theme.button("Open a room for friends");
        create.addActionListener(e -> sendCreate(MessageType.CREATE_ROOM));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        actions.setOpaque(false);
        actions.add(quick);
        actions.add(Box.createHorizontalStrut(10));
        actions.add(create);
        main.add(left(Theme.compact(actions)));
        main.add(Box.createVerticalStrut(22));

        JPanel join = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        join.setOpaque(false);
        join.add(label("Got a room code?  "));
        codeField.setFont(Theme.font(Font.BOLD, 16));
        join.add(codeField);
        join.add(Box.createHorizontalStrut(8));
        JButton joinButton = Theme.button("Join room");
        joinButton.addActionListener(e -> join(codeField.getText()));
        codeField.addActionListener(e -> join(codeField.getText()));
        join.add(joinButton);
        main.add(left(Theme.compact(join)));
        main.add(Box.createVerticalGlue());

        JPanel side = Theme.card(new JPanel(new BorderLayout(0, 10)));
        side.setPreferredSize(new Dimension(340, 400));
        side.add(Theme.title("Rooms waiting for players", 16), BorderLayout.NORTH);
        roomList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        roomList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                JsonNode r = (JsonNode) value;
                String text = "<html><b>" + r.path("code").asText() + "</b>&nbsp;&nbsp;" + r.path("gameName").asText()
                        + "<br><span style='color:#6F7E9B'>hosted by " + escape(r.path("host").asText()) + ", "
                        + r.path("players").asInt() + " of " + r.path("maxPlayers").asInt() + " seats</span></html>";
                JLabel l = (JLabel) super.getListCellRendererComponent(list, text, index, selected, focus);
                l.setBorder(BorderFactory.createEmptyBorder(8, 6, 8, 6));
                return l;
            }
        });
        roomList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && roomList.getSelectedValue() != null) {
                    join(roomList.getSelectedValue().path("code").asText());
                }
            }
        });
        JScrollPane scroll = new JScrollPane(roomList);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        side.add(scroll, BorderLayout.CENTER);
        JButton joinSelected = Theme.button("Join selected room");
        joinSelected.addActionListener(e -> {
            if (roomList.getSelectedValue() != null) {
                join(roomList.getSelectedValue().path("code").asText());
            }
        });
        side.add(joinSelected, BorderLayout.SOUTH);

        add(main, BorderLayout.CENTER);
        add(side, BorderLayout.EAST);
        onGameChanged();
    }

    private void onGameChanged() {
        GameType g = (GameType) gameBox.getSelectedItem();
        int min = Math.max(1, g.minPlayers() - 1);
        int max = g.maxPlayers() - 1;
        int value = Math.max(min, Math.min(max, (Integer) botSpinner.getValue()));
        botSpinner.setModel(new SpinnerNumberModel(value, min, max, 1));
        summary.setText(g.summary());
    }

    private void sendCreate(MessageType type) {
        GameType g = (GameType) gameBox.getSelectedItem();
        ObjectNode msg = ServerConnection.message(type);
        msg.put("game", g.name());
        msg.put("bots", type == MessageType.QUICK_PLAY ? (Integer) botSpinner.getValue() : 0);
        msg.put("difficulty", ((Difficulty) levelBox.getSelectedItem()).name());
        msg.put("rounds", (Integer) roundsBox.getSelectedItem());
        msg.put("isPublic", true);
        window.send(msg);
    }

    private void join(String code) {
        String clean = code == null ? "" : code.trim().toUpperCase();
        if (clean.length() != 5) {
            window.flash("Room codes have 5 letters.", true);
            return;
        }
        ObjectNode msg = ServerConnection.message(MessageType.JOIN_ROOM);
        msg.put("code", clean);
        window.send(msg);
    }

    void refreshRooms() {
        window.send(MessageType.LIST_ROOMS);
    }

    void startAutoRefresh() {
        refresher.start();
    }

    void stopAutoRefresh() {
        refresher.stop();
    }

    void setRooms(JsonNode list) {
        String selected = roomList.getSelectedValue() == null ? null : roomList.getSelectedValue().path("code").asText();
        rooms.clear();
        list.forEach(rooms::addElement);
        for (int i = 0; i < rooms.size(); i++) {
            if (rooms.get(i).path("code").asText().equals(selected)) {
                roomList.setSelectedIndex(i);
            }
        }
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

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
