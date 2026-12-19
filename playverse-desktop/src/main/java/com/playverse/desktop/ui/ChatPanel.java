package com.playverse.desktop.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.util.function.Consumer;

/** Room chat plus a running log of game events. Shared by the lobby and the game screen. */
class ChatPanel extends JPanel {

    private final JTextPane log = new JTextPane();
    private final JTextField input = new JTextField();

    ChatPanel(Consumer<String> onSend) {
        super(new BorderLayout(0, 10));
        Theme.card(this);
        setPreferredSize(new Dimension(300, 400));
        add(Theme.title("Room chat", 15), BorderLayout.NORTH);

        log.setEditable(false);
        log.setFont(Theme.font(Font.PLAIN, 13));
        log.setBackground(Theme.CARD);
        JScrollPane scroll = new JScrollPane(log);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        add(scroll, BorderLayout.CENTER);

        JPanel form = new JPanel(new BorderLayout(6, 0));
        form.setOpaque(false);
        input.putClientProperty("JTextField.placeholderText", "Say something");
        JButton send = Theme.button("Send");
        Runnable submit = () -> {
            String text = input.getText().trim();
            if (!text.isEmpty()) {
                onSend.accept(text);
                input.setText("");
            }
        };
        input.addActionListener(e -> submit.run());
        send.addActionListener(e -> submit.run());
        form.add(input, BorderLayout.CENTER);
        form.add(send, BorderLayout.EAST);
        add(form, BorderLayout.SOUTH);
    }

    void clear() {
        log.setText("");
    }

    void addChat(String name, String color, String text) {
        SimpleAttributeSet who = new SimpleAttributeSet();
        StyleConstants.setBold(who, true);
        StyleConstants.setForeground(who, Theme.color(color));
        append(name + "  ", who);
        SimpleAttributeSet body = new SimpleAttributeSet();
        StyleConstants.setForeground(body, Theme.TEXT);
        append(text + "\n", body);
    }

    void addSystem(String text) {
        SimpleAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setItalic(style, true);
        StyleConstants.setForeground(style, Theme.TEXT_3);
        append(text + "\n", style);
    }

    void addEvent(String text) {
        SimpleAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setForeground(style, Theme.TEXT_2);
        append(text + "\n", style);
    }

    private void append(String text, SimpleAttributeSet style) {
        StyledDocument doc = log.getStyledDocument();
        try {
            doc.insertString(doc.getLength(), text, style);
        } catch (BadLocationException ignored) {
            // cannot happen when appending at the end
        }
        log.setCaretPosition(doc.getLength());
    }
}
