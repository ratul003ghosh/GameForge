package com.playverse.desktop.net;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.protocol.MessageType;

import javax.swing.SwingUtilities;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * The desktop client's link to the game server: a plain {@link Socket} speaking one JSON object per line.
 *
 * <p>Threads on the client side:
 * <ul>
 *   <li><b>server-reader</b>: blocks on {@code readLine()} and hands each message to the Swing
 *       event thread with {@link SwingUtilities#invokeLater}, because Swing is single-threaded;</li>
 *   <li><b>server-writer</b>: a single-thread executor that writes outgoing messages, so a slow
 *       network never freezes the window;</li>
 *   <li>the Swing event thread, which only ever touches the UI.</li>
 * </ul>
 */
public class ServerConnection {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final Socket socket = new Socket();
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "server-writer");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean open = new AtomicBoolean(false);
    private final Consumer<JsonNode> onMessage;
    private final Consumer<String> onClosed;
    private BufferedWriter out;

    /**
     * @param onMessage called on the Swing event thread for every message from the server
     * @param onClosed  called on the Swing event thread once, when the connection ends
     */
    public ServerConnection(Consumer<JsonNode> onMessage, Consumer<String> onClosed) {
        this.onMessage = onMessage;
        this.onClosed = onClosed;
    }

    /** Blocking connect. Call it from a background thread (the UI uses a SwingWorker). */
    public void connect(String host, int port) throws IOException {
        socket.connect(new InetSocketAddress(host, port), 5_000);
        socket.setTcpNoDelay(true);
        out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
        open.set(true);
        Thread reader = new Thread(this::readLoop, "server-reader");
        reader.setDaemon(true);
        reader.start();
    }

    private void readLoop() {
        String reason = "The server closed the connection";
        try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                JsonNode msg;
                try {
                    msg = MAPPER.readTree(line);
                } catch (IOException e) {
                    continue;
                }
                if (MessageType.PING.name().equals(msg.path("type").asText())) {
                    send(message(MessageType.PONG)); // answer the heartbeat straight from this thread
                    continue;
                }
                SwingUtilities.invokeLater(() -> onMessage.accept(msg));
            }
        } catch (IOException e) {
            reason = open.get() ? "Lost connection: " + e.getMessage() : "Disconnected";
        } finally {
            boolean wasOpen = open.getAndSet(false);
            close();
            if (wasOpen) {
                String why = reason;
                SwingUtilities.invokeLater(() -> onClosed.accept(why));
            }
        }
    }

    public static ObjectNode message(MessageType type) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", type.name());
        return node;
    }

    /** Queue a message for the writer thread. Safe to call from any thread. */
    public void send(ObjectNode message) {
        if (!open.get()) {
            return;
        }
        writer.execute(() -> {
            try {
                out.write(MAPPER.writeValueAsString(message));
                out.write('\n');
                out.flush();
            } catch (IOException e) {
                close();
            }
        });
    }

    public void send(MessageType type) {
        send(message(type));
    }

    public boolean isOpen() {
        return open.get();
    }

    public void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // closing anyway
        }
        writer.shutdown();
    }
}
