package com.playverse.api;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.BiConsumer;

/**
 * Execution context provided by the platform to a running game.
 */
public record GameContext(
        String matchId,
        List<String> playerIds,
        Map<String, String> playerNames,
        Random random,
        BiConsumer<String, Map<String, Object>> eventEmitter
) {
    public GameContext {
        playerIds = List.copyOf(playerIds);
        playerNames = Map.copyOf(playerNames);
    }

    public void emitEvent(String eventType, Map<String, Object> data) {
        if (eventEmitter != null) {
            eventEmitter.accept(eventType, data);
        }
    }

    public String playerName(String id) {
        return playerNames.getOrDefault(id, id);
    }
}
