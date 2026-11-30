package com.playverse.desktop;

import com.formdev.flatlaf.FlatDarkLaf;
import com.playverse.desktop.ui.MainWindow;
import com.playverse.desktop.ui.Theme;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * PlayVerse desktop client. Connects to the Spring Boot server's TCP port (5050 by default)
 * and plays in the same rooms as browser players.
 *
 * <p>Run: {@code java -jar arena-desktop/target/PlayVerse-desktop.jar [host] [port] [name] [roomCode]}
 * <br>With a name, the client connects straight away; with a room code it also joins that room.
 */
public final class DesktopClientApp {

    private DesktopClientApp() {
    }

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : com.playverse.shared.protocol.Protocol.DEFAULT_TCP_PORT;

        FlatDarkLaf.setup();
        UIManager.put("Panel.background", Theme.NIGHT);
        UIManager.put("Label.foreground", Theme.TEXT);
        UIManager.put("Component.borderColor", Theme.LINE);
        UIManager.put("Component.arc", 12);
        UIManager.put("Button.arc", 14);
        UIManager.put("TextComponent.arc", 12);
        UIManager.put("Component.focusColor", Theme.SUN);
        UIManager.put("Component.focusWidth", 2);
        UIManager.put("Button.background", Theme.CARD_2);
        UIManager.put("Button.foreground", Theme.TEXT);
        UIManager.put("Button.default.background", Theme.CORAL);
        UIManager.put("Button.default.foreground", java.awt.Color.WHITE);
        UIManager.put("TextField.background", Theme.WELL);
        UIManager.put("TextPane.background", Theme.WELL);
        UIManager.put("ComboBox.background", Theme.WELL);
        UIManager.put("ComboBox.disabledBackground", Theme.WELL);
        UIManager.put("ComboBox.buttonBackground", Theme.WELL);
        UIManager.put("ComboBox.popupBackground", Theme.CARD);
        UIManager.put("ComboBox.selectionBackground", Theme.SUN);
        UIManager.put("ComboBox.selectionForeground", Theme.NIGHT);
        UIManager.put("Spinner.background", Theme.WELL);
        UIManager.put("ProgressBar.foreground", Theme.SUN);
        UIManager.put("List.selectionBackground", Theme.SUN);
        UIManager.put("List.selectionForeground", Theme.NIGHT);
        UIManager.put("ToggleButton.selectedBackground", Theme.SUN);
        UIManager.put("ToggleButton.selectedForeground", Theme.NIGHT);
        UIManager.put("ScrollPane.background", Theme.CARD);
        UIManager.put("OptionPane.background", Theme.CARD);

        SwingUtilities.invokeLater(() -> {
            MainWindow window = new MainWindow(host, port);
            window.setVisible(true);
            if (args.length > 2) {
                window.autoConnect(host, port, args[2], args.length > 3 ? args[3] : null);
            }
        });
    }
}
