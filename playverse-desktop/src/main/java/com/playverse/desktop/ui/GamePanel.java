package com.playverse.desktop.ui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.model.GameType;
import com.playverse.shared.protocol.MessageType;
import com.playverse.desktop.net.ServerConnection;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.HashSet;
import java.util.Set;

/** The match screen: header, whose turn, scores, the board and the chat. */
class GamePanel extends JPanel {

    private final MainWindow window;
    private final JLabel title = Theme.title("Game", 22);
    private final JLabel round = Theme.muted("");
    private final JLabel timer = new JLabel("");
    private final JLabel banner = new HighlightLabel();
    private final JPanel strip = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    private final BoardCanvas board;
    private final JLabel notes = Theme.muted(" ");
    private final JPanel chatSlot = new JPanel(new BorderLayout());
    private JsonNode state;
    private long clockOffset;
    private JDialog overDialog;

    GamePanel(MainWindow window) {
        super(new BorderLayout(18, 18));
        this.window = window;
        setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));
        board = new BoardCanvas(
                move -> {
                    ObjectNode msg = ServerConnection.message(MessageType.MOVE);
                    msg.set("move", move);
                    window.send(msg);
                },
                (vx, vy) -> {
                    ObjectNode msg = ServerConnection.message(MessageType.FLICK);
                    msg.put("vx", vx);
                    msg.put("vy", vy);
                    window.send(msg);
                });

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JPanel head = new JPanel(new BorderLayout(12, 0));
        head.setOpaque(false);
        JPanel headLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        headLeft.setOpaque(false);
        JButton leave = Theme.button("Leave");
        leave.addActionListener(e -> {
            int answer = JOptionPane.showConfirmDialog(this, "Leave this match? A bot will finish your seat.",
                    "Leave match", JOptionPane.OK_CANCEL_OPTION);
            if (answer == JOptionPane.OK_OPTION) {
                window.send(MessageType.LEAVE_ROOM);
            }
        });
        headLeft.add(leave);
        headLeft.add(title);
        headLeft.add(round);
        head.add(headLeft, BorderLayout.WEST);
        timer.setFont(Theme.font(Font.BOLD, 18));
        timer.setForeground(Theme.TEXT_2);
        head.add(timer, BorderLayout.EAST);
        top.add(head);
        top.add(Box.createVerticalStrut(10));
        banner.setFont(Theme.font(Font.BOLD, 18));
        banner.setForeground(Theme.TEXT);
        JPanel bannerRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bannerRow.setOpaque(false);
        bannerRow.add(banner);
        top.add(bannerRow);
        top.add(Box.createVerticalStrut(10));
        strip.setOpaque(false);
        top.add(strip);
        for (java.awt.Component c : top.getComponents()) {
            ((javax.swing.JComponent) c).setAlignmentX(LEFT_ALIGNMENT);
        }

        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.setOpaque(false);
        center.add(top, BorderLayout.NORTH);
        JPanel boardCard = Theme.card(new JPanel(new BorderLayout()));
        boardCard.add(board, BorderLayout.CENTER);
        center.add(boardCard, BorderLayout.CENTER);
        center.add(notes, BorderLayout.SOUTH);

        chatSlot.setOpaque(false);
        chatSlot.setPreferredSize(new Dimension(300, 400));
        add(center, BorderLayout.CENTER);
        add(chatSlot, BorderLayout.EAST);

        new Timer(250, e -> updateTimer()).start();
    }

    void attachChat(ChatPanel chat) {
        chatSlot.add(chat, BorderLayout.CENTER);
        chatSlot.revalidate();
    }

    void render(JsonNode st) {
        state = st;
        clockOffset = st.path("serverTime").asLong() - System.currentTimeMillis();
        GameType game = GameType.parse(st.path("game").asText());
        title.setText(game.displayName());
        round.setText((game == GameType.BULLSEYE ? "End " : "Round ") + st.path("round").asInt() + " of " + st.path("totalRounds").asInt());

        String you = st.path("you").asText();
        String phase = st.path("phase").asText();
        String turnId = st.path("turnPlayerId").asText(null);
        JsonNode turn = player(st, turnId);
        boolean mine = "PLAYING".equals(phase) && you.equals(turnId);
        ((HighlightLabel) banner).mine = mine;
        if (mine) {
            banner.setText("Your turn. " + hint(game));
        } else if ("PLAYING".equals(phase) && turn != null) {
            boolean bot = turn.path("bot").asBoolean() || turn.path("replacedByBot").asBoolean();
            banner.setText(turn.path("name").asText() + (bot ? " is thinking" : "'s turn"));
        } else if ("MOVING".equals(phase)) {
            banner.setText("Flick!");
        } else {
            banner.setText(st.path("outcome").path("summary").asText("Round over"));
        }

        strip.removeAll();
        Set<String> alive = null;
        if (st.path("board").has("alive")) {
            alive = new HashSet<>();
            for (JsonNode a : st.path("board").path("alive")) alive.add(a.asText());
        }
        for (JsonNode p : st.path("players")) {
            String id = p.path("id").asText();
            JLabel chip = new JLabel(p.path("name").asText() + (id.equals(you) ? " (you)" : "") + "   " + score(game, p));
            chip.setIcon(new LobbyPanel.InkDot(Theme.color(p.path("color").asText())));
            chip.setIconTextGap(8);
            chip.setOpaque(true);
            chip.setBackground(Theme.CARD);
            boolean isTurn = id.equals(turnId) && !"ROUND_OVER".equals(phase);
            chip.setBorder(BorderFactory.createCompoundBorder(
                    isTurn ? BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.SUN, 2, true),
                            BorderFactory.createMatteBorder(0, 0, 4, 0, Theme.SUN))
                            : BorderFactory.createLineBorder(Theme.LINE, 1, true),
                    BorderFactory.createEmptyBorder(5, 10, 5, 12)));
            if (alive != null && !alive.contains(id)) {
                chip.setForeground(Theme.TEXT_3);
            }
            strip.add(chip);
        }
        strip.revalidate();
        strip.repaint();

        notes.setText(notesFor(game, st.path("board")));
        board.setState(st);
        updateTimer();
    }

    void frame(JsonNode bodies) {
        board.setFrame(bodies);
    }

    private static String hint(GameType game) {
        String id = game != null ? game.id() : "";
        return switch (id) {
            case "tic-tac-toe" -> "Click a square.";
            case "dots-boxes", "dots-and-boxes" -> "Click between two dots.";
            case "bingo" -> "Click a number to call it.";
            case "bullseye", "pen-fight", "desk-duel" -> "Drag back from your pen like a slingshot, then release!";
            default -> "Make your move!";
        };
    }

    private static String score(GameType game, JsonNode p) {
        String id = game != null ? game.id() : "";
        return switch (id) {
            case "dots-boxes", "dots-and-boxes" -> p.path("points").asInt() + " pts (" + p.path("roundPoints").asInt() + " this round)";
            case "bullseye" -> p.path("points").asInt() + " pts (" + p.path("roundPoints").asInt() + " this end)";
            case "bingo" -> p.path("wins").asInt() + " wins, " + p.path("roundPoints").asInt() + " lines";
            default -> p.path("wins").asInt() + (p.path("wins").asInt() == 1 ? " win" : " wins");
        };
    }

    private static String notesFor(GameType game, JsonNode b) {
        String id = game != null ? game.id() : "";
        return switch (id) {
            case "tic-tac-toe" -> "First to three in a row wins the round.";
            case "dots-boxes", "dots-and-boxes" -> "Close a box to keep it and draw again. Most boxes wins.";
            case "bingo" -> {
                StringBuilder sb = new StringBuilder("Called: ");
                b.path("called").forEach(n -> sb.append(n.asInt()).append("  "));
                yield b.path("called").isEmpty() ? "No numbers called yet." : sb.toString();
            }
            case "bullseye" -> "Rings score 10, 5, 3 and 1. A pen that stops before the dashed line is taken off the table.";
            case "pen-fight", "desk-duel" -> "Pens that slide off the desk are out. Turn " + Math.min(b.path("turnsTaken").asInt() + 1,
                    b.path("turnLimit").asInt()) + " of " + b.path("turnLimit").asInt() + ".";
            default -> "Good luck!";
        };
    }

    private static JsonNode player(JsonNode st, String id) {
        if (id == null) return null;
        for (JsonNode p : st.path("players")) {
            if (p.path("id").asText().equals(id)) return p;
        }
        return null;
    }

    private void updateTimer() {
        if (state == null || !"PLAYING".equals(state.path("phase").asText()) || state.path("turnEndsAt").asLong() == 0) {
            timer.setText("");
            return;
        }
        long left = Math.max(0, (state.path("turnEndsAt").asLong() - (System.currentTimeMillis() + clockOffset) + 999) / 1000);
        timer.setText(left + "s");
        timer.setForeground(left <= 5 ? Theme.RED : Theme.TEXT_2);
    }

    // ------------------------------------------------------------------ match over

    void showMatchOver(JsonNode over, boolean host) {
        hideMatchOver();
        String me = window.myId();
        GameType game = GameType.parse(over.path("game").asText());
        JsonNode standings = over.path("standings");
        int firsts = 0;
        String firstName = "";
        boolean iWon = false;
        for (JsonNode s : standings) {
            if (s.path("place").asInt() == 1) {
                firsts++;
                firstName = s.path("name").asText();
                iWon |= s.path("playerId").asText().equals(me);
            }
        }
        String heading = firsts > 1 ? "Shared win" : iWon ? "You won" : firstName + " won";

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(BorderFactory.createEmptyBorder(22, 26, 20, 26));
        content.setBackground(Theme.CARD);
        JLabel h = Theme.title(heading, 28);
        content.add(h);
        content.add(Box.createVerticalStrut(4));
        content.add(Theme.muted(game.displayName()));
        content.add(Box.createVerticalStrut(14));
        for (JsonNode s : standings) {
            String score = game.scoring() == GameType.Scoring.POINTS ? s.path("points").asInt() + " pts"
                    : s.path("wins").asInt() + (s.path("wins").asInt() == 1 ? " win" : " wins");
            JLabel row = new JLabel(s.path("place").asInt() + ".   " + s.path("name").asText()
                    + (s.path("playerId").asText().equals(me) ? " (you)" : "") + "   " + score);
            row.setIcon(new LobbyPanel.InkDot(Theme.color(s.path("color").asText("#6F7E9B"))));
            row.setIconTextGap(10);
            row.setFont(Theme.font(s.path("place").asInt() == 1 ? Font.BOLD : Font.PLAIN, 15));
            row.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));
            content.add(row);
        }
        content.add(Box.createVerticalStrut(14));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.setOpaque(false);
        if (host) {
            JButton again = Theme.primary("Play again");
            again.addActionListener(e -> window.send(MessageType.REMATCH));
            JButton change = Theme.button("Change game");
            change.addActionListener(e -> window.send(MessageType.BACK_TO_LOBBY));
            buttons.add(again);
            buttons.add(Box.createHorizontalStrut(8));
            buttons.add(change);
            buttons.add(Box.createHorizontalStrut(8));
        }
        JButton leave = Theme.button("Leave room");
        leave.addActionListener(e -> window.send(MessageType.LEAVE_ROOM));
        buttons.add(leave);
        buttons.setAlignmentX(LEFT_ALIGNMENT);
        content.add(buttons);
        if (!host) {
            content.add(Box.createVerticalStrut(10));
            content.add(Theme.muted("Waiting for the host to start another match."));
        }
        for (java.awt.Component c : content.getComponents()) {
            ((javax.swing.JComponent) c).setAlignmentX(LEFT_ALIGNMENT);
        }

        overDialog = new JDialog(window, "Match over", false);
        overDialog.setContentPane(content);
        overDialog.pack();
        overDialog.setMinimumSize(new Dimension(380, overDialog.getHeight()));
        overDialog.setLocationRelativeTo(window);
        overDialog.setVisible(true);
    }

    void hideMatchOver() {
        if (overDialog != null) {
            overDialog.dispose();
            overDialog = null;
        }
    }

    /** A label that gets a highlighter swipe under its text when it's your turn. */
    private static final class HighlightLabel extends JLabel {
        boolean mine;

        @Override
        protected void paintComponent(Graphics g) {
            if (mine) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = g2.getFontMetrics(getFont()).stringWidth("Your turn.");
                g2.setColor(Theme.SUN);
                g2.fillRect(0, getHeight() / 2, w + 4, getHeight() / 2 - 2);
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }
}
