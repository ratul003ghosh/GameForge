package com.playverse.api;

/**
 * Factory contract discovered via Java ServiceLoader to instantiate games dynamically.
 */
public interface GameProvider {
    /**
     * Unique machine identifier matching the manifest providerId (e.g. "pen-fight-provider").
     */
    String getProviderId();

    /**
     * Human-readable display label.
     */
    String getDisplayName();

    /**
     * Instantiates a new game session.
     */
    MiniGame createGame();

    /**
     * Checks if this provider supports the requested game mode.
     */
    default boolean supportsMode(String mode) {
        return true;
    }
}
