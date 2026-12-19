package com.playverse.server.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Thread pools shared across the server.
 *
 * <ul>
 *   <li><b>aiExecutor</b>: CPU-bound work. Bots search for their best move here (minimax for
 *       Tic-Tac-Toe, dozens of simulated flicks for the physics games) so a slow search never
 *       blocks a room's game loop.</li>
 *   <li><b>dbExecutor</b>: finished matches are written to the database here, off the game loop.</li>
 * </ul>
 * Each room also owns a single-threaded game loop (see GameRoom), and the TCP server owns its
 * own client pool (see TcpGameServer).
 */
@Configuration
public class ExecutorConfig {

    @Bean(name = "aiExecutor", destroyMethod = "shutdownNow")
    public ThreadPoolExecutor aiExecutor(ArenaProperties properties) {
        int size = properties.threads().aiPoolSize() > 0
                ? properties.threads().aiPoolSize()
                : Math.max(2, Runtime.getRuntime().availableProcessors());
        ThreadPoolExecutor executor = new ThreadPoolExecutor(size, size, 30, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(1_000), new NamedThreadFactory("ai-worker-", true),
                new ThreadPoolExecutor.CallerRunsPolicy());
        executor.allowCoreThreadTimeOut(true);
        return executor;
    }

    @Bean(name = "dbExecutor")
    public ThreadPoolTaskExecutor dbExecutor(ArenaProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.threads().dbPoolSize());
        executor.setMaxPoolSize(properties.threads().dbPoolSize());
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("db-writer-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        executor.initialize();
        return executor;
    }
}
