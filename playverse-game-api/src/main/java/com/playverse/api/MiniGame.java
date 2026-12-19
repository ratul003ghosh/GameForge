package com.playverse.api;

import java.util.Map;

/**
 * Fundamental game contract implemented by all PlayVerse minigames.
 */
public interface MiniGame {
    String getGameId();
    void initialize(GameContext context, GameConfig config);
    void start();
    void applyAction(String playerId, GameAction action);
    void handleTimeout(String playerId);
    GameStatus getStatus();
    String getCurrentTurnPlayerId();
    Map<String, Object> getView(String viewerPlayerId);
    GameResult getResult();
    default void stop() {}
}
