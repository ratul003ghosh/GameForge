package com.playverse.desktop.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.border.Border;
import java.awt.Color;
import java.awt.Font;

/** The same palette as the web client: a violet room, a wooden desk, cream paper and one sunny yellow. */
public final class Theme {

    // the room and the cards (same palette as the web client)
    public static final Color NIGHT = new Color(0x0D0A22);
    public static final Color CARD = new Color(0x221B42);
    public static final Color CARD_2 = new Color(0x2E2658);
    public static final Color WELL = new Color(0x15112E);
    public static final Color LINE = new Color(0x463C78);
    public static final Color TEXT = new Color(0xF4F1FF);
    public static final Color TEXT_2 = new Color(0xC9C1F0);
    public static final Color TEXT_3 = new Color(0x9389C6);
    public static final Color CORAL = new Color(0xFF7A59);   // main buttons
    public static final Color SUN = new Color(0xFFD23F);     // selection, whose turn
    public static final Color RED = new Color(0xFF6B7D);
    // on the desk
    public static final Color WOOD = new Color(0xB5733E);
    public static final Color CREAM = new Color(0xFBF6E8);
    public static final Color PAPER_LINE = new Color(96, 132, 196, 64);
    public static final Color BOARD_INK = new Color(0x2B2A3D);
    public static final Color PEN_RED = new Color(0xE5484D);

    public static final String[] INKS = {
            "#1F4FD1", "#D7263D", "#13896F", "#7B3FD1", "#E07A12", "#0E7C9A", "#C2187A", "#3D4A5C"
    };

    private Theme() {
    }

    public static Color color(String hex) {
        try {
            return Color.decode(hex);
        } catch (RuntimeException e) {
            return TEXT_3;
        }
    }

    /** Mixes a colour towards white by {@code amount} (0..1). */
    public static Color lighter(Color c, double amount) {
        return new Color((int) (c.getRed() + (255 - c.getRed()) * amount), (int) (c.getGreen() + (255 - c.getGreen()) * amount),
                (int) (c.getBlue() + (255 - c.getBlue()) * amount));
    }

    /** Mixes a colour towards black by {@code amount} (0..1). */
    public static Color darker(Color c, double amount) {
        return new Color((int) (c.getRed() * (1 - amount)), (int) (c.getGreen() * (1 - amount)), (int) (c.getBlue() * (1 - amount)));
    }

    public static Color alpha(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
    }

    public static Font font(int style, float size) {
        return new Font(Font.SANS_SERIF, style, Math.round(size));
    }

    public static JLabel title(String text, float size) {
        JLabel label = new JLabel(text);
        label.setFont(font(Font.BOLD, size));
        label.setForeground(TEXT);
        return label;
    }

    public static JLabel muted(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(TEXT_2);
        return label;
    }

    public static JButton primary(String text) {
        JButton button = new JButton(text);
        button.putClientProperty("JButton.buttonType", "roundRect");
        button.setBackground(CORAL);
        button.setForeground(Color.WHITE);
        button.setFont(font(Font.BOLD, 14));
        button.setMargin(new java.awt.Insets(9, 18, 9, 18));
        return button;
    }

    public static JButton button(String text) {
        JButton button = new JButton(text);
        button.setFont(font(Font.BOLD, 13));
        button.setMargin(new java.awt.Insets(7, 14, 7, 14));
        return button;
    }

    public static Border panelBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE, 1, true),
                BorderFactory.createEmptyBorder(14, 16, 14, 16));
    }

    /** Stops BoxLayout from stretching a row taller than it needs to be. */
    public static <T extends JComponent> T compact(T component) {
        component.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, component.getPreferredSize().height));
        return component;
    }

    /** "NORMAL" -> "Normal", for showing enum values. */
    public static String nice(Object value) {
        String s = String.valueOf(value).toLowerCase().replace('_', ' ');
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public static <T extends JComponent> T card(T component) {
        component.setBackground(CARD);
        component.setOpaque(true);
        component.setBorder(panelBorder());
        return component;
    }
}
