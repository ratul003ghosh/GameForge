package com.playverse.server.monitor;

import com.playverse.shared.protocol.Transport;
import com.playverse.server.net.SessionRegistry;
import com.playverse.server.net.tcp.TcpGameServer;
import com.playverse.server.room.RoomManager;
import com.playverse.server.room.RoomStatus;
import com.playverse.server.room.RoomSummary;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Live numbers about connections and threads, shown in the web client's "Server" panel.
 * Useful for demonstrating how the server uses threads while people play.
 */
@Component
public class ServerMonitor {

    private final long startedAt = System.currentTimeMillis();
    private final SessionRegistry sessions;
    private final RoomManager rooms;
    private final TcpGameServer tcpServer;
    private final ThreadPoolExecutor aiExecutor;
    private final ThreadPoolTaskExecutor dbExecutor;

    public ServerMonitor(SessionRegistry sessions, RoomManager rooms, TcpGameServer tcpServer,
                         @Qualifier("aiExecutor") ThreadPoolExecutor aiExecutor,
                         @Qualifier("dbExecutor") ThreadPoolTaskExecutor dbExecutor) {
        this.sessions = sessions;
        this.rooms = rooms;
        this.tcpServer = tcpServer;
        this.aiExecutor = aiExecutor;
        this.dbExecutor = dbExecutor;
    }

    public record Status(long uptimeSeconds, int tcpPort, Connections connections, Rooms rooms, Threads threads) {
    }

    public record Connections(long tcp, long websocket, long total) {
    }

    public record Rooms(int total, long playing, long waiting) {
    }

    public record Threads(int jvmLive, Map<String, Integer> byRole, Pool tcpClients, Pool aiWorkers, Pool dbWriters) {
    }

    public record Pool(int size, int active, long completedTasks, int queued) {
    }

    public Status status() {
        long tcp = sessions.count(Transport.TCP);
        long ws = sessions.count(Transport.WEBSOCKET);
        List<RoomSummary> all = rooms.allRooms();
        long playing = all.stream().filter(r -> r.status() == RoomStatus.PLAYING).count();

        ThreadPoolExecutor db = dbExecutor.getThreadPoolExecutor();
        Threads threads = new Threads(
                ManagementFactory.getThreadMXBean().getThreadCount(),
                threadsByRole(),
                new Pool(tcpServer.poolSize(), tcpServer.activeThreads(), 0, 0),
                new Pool(aiExecutor.getPoolSize(), aiExecutor.getActiveCount(), aiExecutor.getCompletedTaskCount(),
                        aiExecutor.getQueue().size()),
                new Pool(db.getPoolSize(), db.getActiveCount(), db.getCompletedTaskCount(), db.getQueue().size()));

        return new Status((System.currentTimeMillis() - startedAt) / 1000, tcpServer.port(),
                new Connections(tcp, ws, tcp + ws),
                new Rooms(all.size(), playing, all.size() - playing),
                threads);
    }

    /** Counts live threads by the role their name gives away (room-, tcp-client-, ai-worker-, ...). */
    private static Map<String, Integer> threadsByRole() {
        Map<String, Integer> roles = new TreeMap<>();
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            String name = thread.getName();
            String role;
            if (name.startsWith("room-")) role = "Room game loops";
            else if (name.startsWith("tcp-client-")) role = "TCP client readers/writers";
            else if (name.startsWith("tcp-acceptor")) role = "TCP acceptor";
            else if (name.startsWith("ai-worker-")) role = "Bot AI workers";
            else if (name.startsWith("db-writer-")) role = "Database writers";
            else if (name.startsWith("http-nio-")) role = "HTTP / WebSocket (Tomcat)";
            else if (name.startsWith("scheduling-")) role = "Scheduler (heartbeat, cleanup)";
            else continue;
            roles.merge(role, 1, Integer::sum);
        }
        return roles;
    }
}
