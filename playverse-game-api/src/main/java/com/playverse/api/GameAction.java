package com.playverse.api;

import java.util.Map;

/**
 * Base interface representing an intentional action performed by a player in a game.
 */
public interface GameAction {
    String type();
    default Map<String, Object> payload() {
        return Map.of();
    }
}
