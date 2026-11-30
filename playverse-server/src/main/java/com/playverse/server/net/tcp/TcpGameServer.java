package com.playverse.server.net.tcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.playverse.server.config.ArenaProperties;
import com.playverse.server.config.NamedThreadFactory;
import com.playverse.server.net.MessageRouter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * The raw TCP game server used by the desktop client.
 *
 * <p>Threads:
 * <ul>
 *   <li><b>tcp-acceptor</b>: loops on {@link ServerSocket#accept()} and hands every new socket off;</li>
 *   <li><b>tcp-client-N</b>: a pool that runs a reader and a writer for each connected client.</li>
 * </ul>
 * Spring starts and stops this together with the web server (SmartLifecycle).
 */
@Component
public class TcpGameServer implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(TcpGameServer.class);

    private final MessageRouter router;
    private final ObjectMapper mapper;
    private final ArenaProperties.Tcp config;
    private final Set<TcpConnection> connections = ConcurrentHashMap.newKeySet();

    private volatile boolean running;
    private volatile int boundPort = -1;
    private ServerSocket serverSocket;
    private Thread acceptor;
    private ThreadPoolExecutor clientPool;

    public TcpGameServer(MessageRouter router, ObjectMapper mapper, ArenaProperties properties) {
        this.router = router;
        this.mapper = mapper;
        this.config = properties.tcp();
    }

    @Override
    public synchronized void start() {
        if (!config.enabled() || running) {
            return;
        }
        try {
            serverSocket = new ServerSocket();
            serverSocket.setReuseAddress(true);
            serverSocket.bind(new InetSocketAddress(config.port()));
            boundPort = serverSocket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("Could not open TCP game port " + config.port()
                    + ". Is another copy of the server running? Change arena.tcp.port to use a different port.", e);
        }
        // Two threads per client (reader + writer). SynchronousQueue: never queue a client, start a thread or refuse.
        clientPool = new ThreadPoolExecutor(0, config.maxClients() * 2, 60, TimeUnit.SECONDS,
                new SynchronousQueue<>(), new NamedThreadFactory("tcp-client-", true));
        running = true;
        acceptor = new NamedThreadFactory("tcp-acceptor", true).newThread(this::acceptLoop);
        acceptor.start();
        log.info("TCP game server listening on port {}", boundPort);
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                socket.setTcpNoDelay(true);
                socket.setKeepAlive(true);
                if (connections.size() >= config.maxClients()) {
                    reject(socket, "The server is full. Try again later.");
                    continue;
                }
                TcpConnection connection = new TcpConnection(socket, router, mapper, () -> {});
                connections.add(connection);
                try {
                    clientPool.execute(() -> {
                        try {
                            connection.readLoop();
                        } finally {
                            connections.remove(connection);
                        }
                    });
                    clientPool.execute(connection::writeLoop);
                } catch (RejectedExecutionException e) {
                    connections.remove(connection);
                    connection.close("no free threads");
                }
            } catch (SocketException e) {
                if (running) {
                    log.warn("TCP accept failed: {}", e.getMessage());
                }
            } catch (IOException e) {
                log.warn("TCP accept failed", e);
            }
        }
    }

    private static void reject(Socket socket, String reason) {
        try (socket; OutputStream out = socket.getOutputStream()) {
            String line = "{\"type\":\"ERROR\",\"code\":\"SERVER_FULL\",\"message\":\"" + reason + "\"}\n";
            out.write(line.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // the client went away
        }
    }

    @Override
    public synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        try {
            serverSocket.close();
        } catch (IOException ignored) {
            // closing anyway
        }
        connections.forEach(c -> c.close("server stopping"));
        clientPool.shutdownNow();
        log.info("TCP game server stopped");
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    /** Actual port, useful when the configured port is 0 (tests). */
    public int port() {
        return boundPort;
    }

    public int connectionCount() {
        return connections.size();
    }

    public int activeThreads() {
        return clientPool == null ? 0 : clientPool.getActiveCount();
    }

    public int poolSize() {
        return clientPool == null ? 0 : clientPool.getPoolSize();
    }
}
