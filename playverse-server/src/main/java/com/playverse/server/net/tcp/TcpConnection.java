package com.playverse.server.net.tcp;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.protocol.Protocol;
import com.playverse.shared.protocol.Transport;
import com.playverse.server.net.ClientConnection;
import com.playverse.server.net.MessageRouter;
import com.playverse.server.net.Messages;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One desktop client connected over a plain TCP socket. Messages are JSON, one per line.
 *
 * <p>Each connection uses two threads from the TCP client pool:
 * <ul>
 *   <li><b>reader</b>: blocks on the socket, parses each line and hands it to the router;</li>
 *   <li><b>writer</b>: takes messages from an outbound queue and writes them to the socket.</li>
 * </ul>
 * The queue is a producer/consumer hand-off: room threads put messages in and return at once,
 * so one slow client can never stall a game for everyone else.
 */
public class TcpConnection implements ClientConnection {

    private static final Logger log = LoggerFactory.getLogger(TcpConnection.class);
    private static final String POISON = "\u0000close";
    private static final int OUTBOUND_LIMIT = 1_000;

    private final String id = UUID.randomUUID().toString();
    private final Socket socket;
    private final MessageRouter router;
    private final ObjectMapper mapper;
    private final Runnable onClosed;
    private final BlockingQueue<String> outbound = new LinkedBlockingQueue<>(OUTBOUND_LIMIT);
    private final AtomicBoolean open = new AtomicBoolean(true);
    private final AtomicBoolean disconnectReported = new AtomicBoolean(false);

    public TcpConnection(Socket socket, MessageRouter router, ObjectMapper mapper, Runnable onClosed) {
        this.socket = socket;
        this.router = router;
        this.mapper = mapper;
        this.onClosed = onClosed;
    }

    /** Reader thread body. */
    public void readLoop() {
        router.onConnect(this);
        try (Reader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while (open.get() && (line = readLine(reader)) != null) {
                if (!line.isBlank()) {
                    router.onMessage(this, line);
                }
            }
        } catch (LineTooLongException e) {
            send(Messages.error("TOO_LONG", "Messages must be shorter than " + Protocol.MAX_LINE_LENGTH + " characters"));
            log.warn("Client {} sent an oversized line", remoteAddress());
        } catch (IOException e) {
            if (open.get()) {
                log.debug("Read from {} failed: {}", remoteAddress(), e.getMessage());
            }
        } finally {
            close("reader finished");
            if (disconnectReported.compareAndSet(false, true)) {
                router.onDisconnect(this);
            }
        }
    }

    /** Writer thread body. */
    public void writeLoop() {
        try (Writer writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
            while (true) {
                String line = outbound.take();
                if (POISON.equals(line)) {
                    break;
                }
                writer.write(line);
                writer.write('\n');
                // Flush once the queue is drained, so a burst of messages goes out in one packet.
                if (outbound.isEmpty()) {
                    writer.flush();
                }
            }
            writer.flush();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            log.debug("Write to {} failed: {}", remoteAddress(), e.getMessage());
        } finally {
            close("writer finished");
        }
    }

    @Override
    public void send(ObjectNode message) {
        if (!open.get()) {
            return;
        }
        try {
            if (!outbound.offer(mapper.writeValueAsString(message))) {
                log.warn("Client {} is not reading; closing it", remoteAddress());
                close("outbound queue full");
            }
        } catch (JsonProcessingException e) {
            log.error("Could not encode message", e);
        }
    }

    @Override
    public void close(String reason) {
        if (open.compareAndSet(true, false)) {
            log.debug("Closing TCP client {}: {}", remoteAddress(), reason);
            outbound.clear();
            outbound.offer(POISON);
            try {
                socket.shutdownOutput();
            } catch (IOException ignored) {
                // already closed
            }
            try {
                socket.close();
            } catch (IOException ignored) {
                // already closed
            }
            onClosed.run();
        }
    }

    @Override
    public boolean isOpen() {
        return open.get();
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public Transport transport() {
        return Transport.TCP;
    }

    @Override
    public String remoteAddress() {
        return socket.getRemoteSocketAddress() == null ? "?" : socket.getRemoteSocketAddress().toString();
    }

    /** Reads one line, refusing lines longer than the protocol allows. Returns null at end of stream. */
    private static String readLine(Reader reader) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = reader.read()) != -1) {
            if (c == '\n') {
                return sb.toString();
            }
            if (c != '\r') {
                if (sb.length() >= Protocol.MAX_LINE_LENGTH) {
                    throw new LineTooLongException();
                }
                sb.append((char) c);
            }
        }
        return sb.isEmpty() ? null : sb.toString();
    }

    private static final class LineTooLongException extends IOException {
    }
}
