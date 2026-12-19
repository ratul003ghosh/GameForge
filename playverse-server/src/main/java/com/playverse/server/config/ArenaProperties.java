package com.playverse.server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings under the "arena" prefix in application.properties.
 */
@ConfigurationProperties(prefix = "arena")
public record ArenaProperties(
        @DefaultValue Tcp tcp,
        @DefaultValue Game game,
        @DefaultValue Threads threads) {

    /**
     * @param enabled            start the raw TCP game server
     * @param port               port for desktop clients (0 = pick a free port, used in tests)
     * @param maxClients         most TCP clients connected at once
     * @param idleTimeoutSeconds drop a client (TCP or WebSocket) that has been silent this long
     */
    public record Tcp(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("5050") int port,
            @DefaultValue("200") int maxClients,
            @DefaultValue("40") int idleTimeoutSeconds) {
    }

    /**
     * @param turnSeconds       time limit for a paper-game turn
     * @param flickSeconds      time limit for a flick turn
     * @param roundBreakSeconds pause between rounds
     * @param maxRooms          most rooms open at once
     * @param botThinkMinMs     shortest pause before a bot moves (so people can follow along)
     * @param botThinkMaxMs     longest pause before a bot moves
     */
    public record Game(
            @DefaultValue("25") int turnSeconds,
            @DefaultValue("30") int flickSeconds,
            @DefaultValue("3") int roundBreakSeconds,
            @DefaultValue("500") int maxRooms,
            @DefaultValue("650") int botThinkMinMs,
            @DefaultValue("1300") int botThinkMaxMs) {
    }

    /**
     * @param aiPoolSize threads that compute bot moves (0 = number of CPU cores)
     * @param dbPoolSize threads that write finished matches to the database. One writer keeps
     *                   player-profile updates in order, so two matches can't race on the same name
     */
    public record Threads(
            @DefaultValue("0") int aiPoolSize,
            @DefaultValue("1") int dbPoolSize) {
    }
}
