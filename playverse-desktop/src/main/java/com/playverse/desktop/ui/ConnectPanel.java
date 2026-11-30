package com.playverse.desktop.ui;

import com.playverse.shared.protocol.Protocol;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.RenderingHints;
import java.util.prefs.Preferences;

/** First screen: where the server is and who you are. */
class ConnectPanel extends JPanel {

    private final Preferences prefs = Preferences.userNodeForPackage(ConnectPanel.class);
    private final JTextField hostField = new JTextField(16);
    private final JTextField portField = new JTextField(6);
    private final JTextField nameField = new JTextField(16);
    private final JTextField codeField = new JTextField(6);
    private final JLabel error = new JLabel(" ");
    private final JButton connectButton = Theme.primary("Connect");
    private String ink;

    ConnectPanel(MainWindow window, String host, int port) {
        super(new GridBagLayout());
        setBackground(Theme.NIGHT);

        hostField.setText(host);
        portField.setText(String.valueOf(port));
        nameField.setText(prefs.get("name", System.getProperty("user.name", "Player")));
        ink = prefs.get("ink", Theme.INKS[0]);
        codeField.putClientProperty("JTextField.placeholderText", "optional");

        JPanel card = Theme.card(new JPanel());
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.LINE, 1, true),
                BorderFactory.createEmptyBorder(28, 32, 28, 32)));

        JLabel title = Theme.title("<html><span style='color:#FFB238'>Ink</span><span style='color:#BBA9FF'>Arena</span></html>", 30);
        JLabel lede = Theme.muted("Desktop client. Connects to the game server over a TCP socket.");
        card.add(left(title));
        card.add(Box.createVerticalStrut(6));
        card.add(left(lede));
        card.add(Box.createVerticalStrut(22));

        card.add(left(row(field("Server", hostField), field("TCP port", portField))));
        card.add(Box.createVerticalStrut(12));
        card.add(left(row(field("Your name", nameField), field("Room code", codeField))));
        card.add(Box.createVerticalStrut(12));
        card.add(left(Theme.muted("Your ink")));
        card.add(Box.createVerticalStrut(6));
        card.add(left(inkRow()));
        card.add(Box.createVerticalStrut(20));

        connectButton.addActionListener(e -> {
            error.setText(" ");
            int p;
            try {
                p = Integer.parseInt(portField.getText().trim());
            } catch (NumberFormatException ex) {
                showError("The port must be a number, usually " + Protocol.DEFAULT_TCP_PORT + ".");
                return;
            }
            String name = nameField.getText().trim();
            if (name.isEmpty()) {
                showError("Type a name so other players know who you are.");
                return;
            }
            prefs.put("name", name);
            prefs.put("ink", ink);
            window.connect(hostField.getText().trim(), p, name, ink, codeField.getText().trim().toUpperCase());
        });
        card.add(left(connectButton));
        card.add(Box.createVerticalStrut(10));
        error.setForeground(Theme.RED);
        card.add(left(error));

        add(card);
    }

    private JPanel inkRow() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        row.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        for (String hex : Theme.INKS) {
            JToggleButton swatch = new JToggleButton() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    if (isSelected()) {
                        g2.setColor(Theme.SUN);
                        g2.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
                    }
                    g2.setColor(Color.WHITE);
                    g2.fillOval(3, 3, getWidth() - 7, getHeight() - 7);
                    g2.setColor(Theme.color(hex));
                    g2.fillOval(5, 5, getWidth() - 11, getHeight() - 11);
                    g2.dispose();
                }
            };
            swatch.setPreferredSize(new Dimension(32, 32));
            swatch.setContentAreaFilled(false);
            swatch.setBorderPainted(false);
            swatch.setFocusPainted(true);
            swatch.setToolTipText("Ink " + hex);
            swatch.setSelected(hex.equalsIgnoreCase(ink));
            swatch.addActionListener(e -> ink = hex);
            group.add(swatch);
            row.add(swatch);
        }
        return row;
    }

    private static JPanel field(String label, JTextField input) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        JLabel l = Theme.muted(label);
        l.setFont(Theme.font(Font.BOLD, 12));
        panel.add(left(l));
        panel.add(Box.createVerticalStrut(4));
        input.setFont(Theme.font(Font.PLAIN, 15));
        panel.add(left(input));
        return panel;
    }

    private static JPanel row(JPanel a, JPanel b) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        row.setOpaque(false);
        row.add(a);
        row.add(Box.createHorizontalStrut(14));
        row.add(b);
        return row;
    }

    private static <T extends Component> T left(T c) {
        if (c instanceof javax.swing.JComponent jc) {
            jc.setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        return c;
    }

    void setBusy(boolean busy) {
        connectButton.setEnabled(!busy);
        connectButton.setText(busy ? "Connecting" : "Connect");
    }

    void showError(String message) {
        error.setText(message);
    }
}
