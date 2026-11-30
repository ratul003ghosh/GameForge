package com.playverse.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * PlayVerse game server.
 *
 * <p>One process serves three kinds of traffic:
 * <ul>
 *   <li>HTTP on 8080: the web client (static files) and a small REST API</li>
 *   <li>WebSocket on 8080/ws: real-time play from the browser</li>
 *   <li>Raw TCP on 5050: real-time play from the Java desktop client</li>
 * </ul>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
@EnableAsync
public class PlayVerseServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(PlayVerseServerApplication.class, args);
    }
}
