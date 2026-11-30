package com.playverse.api.registry;

import com.playverse.api.GameProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Validates dynamic world and game discovery without hardcoding.
 */
class DynamicRegistryTest {

    private WorldRegistry worldRegistry;
    private GameRegistry gameRegistry;

    @BeforeEach
    void setUp() {
        worldRegistry = new WorldRegistry();
        gameRegistry = new GameRegistry();
    }

    @Test
    @DisplayName("WorldRegistry dynamically loads manifests from resources")
    void testWorldRegistryDiscovery() {
        worldRegistry.discoverWorlds();
        List<WorldManifest> worlds = worldRegistry.getAllWorlds();
        assertNotNull(worlds, "World list should not be null");
        assertFalse(worlds.isEmpty(), "Should discover at least 1 world manifest");

        Optional<WorldManifest> rewindRow = worldRegistry.getWorld("rewind-row");
        assertTrue(rewindRow.isPresent(), "Rewind Row world must be discoverable");
        assertEquals("Rewind Row", rewindRow.get().name());
        assertTrue(rewindRow.get().enabled(), "Rewind Row should be enabled");
        assertTrue(rewindRow.get().gameIds().contains("pen-fight"));
    }

    @Test
    @DisplayName("GameRegistry dynamically loads manifests and matches with SPI providers")
    void testGameRegistryDiscovery() {
        gameRegistry.discover();
        List<GameManifest> availableGames = gameRegistry.getAvailableGames();
        assertNotNull(availableGames, "Available games list should not be null");
        assertFalse(availableGames.isEmpty(), "Should discover available games");

        Optional<GameManifest> penFight = gameRegistry.getManifest("pen-fight");
        assertTrue(penFight.isPresent(), "pen-fight manifest must be present");
        assertEquals("Pen Fight", penFight.get().name());
        assertEquals("rewind-row", penFight.get().worldId());

        Optional<GameProvider> penFightProvider = gameRegistry.getGameProvider("pen-fight");
        assertTrue(penFightProvider.isPresent(), "Pen Fight SPI provider should be discovered");
        assertEquals("pen-fight-provider", penFightProvider.get().getProviderId());
    }

    @Test
    @DisplayName("Disabling a game in manifest gracefully excludes it from available games")
    void testDisabledGameExclusion() {
        GameManifest manifest = new GameManifest(
                "disabled-game",
                "Disabled Game",
                "Testing disabled game",
                "rewind-row",
                false,
                "TEST",
                "CASUAL",
                "pen-fight-provider",
                "assets/test",
                List.of("NORMAL"),
                List.of("SINGLE_PLAYER")
        );

        gameRegistry.registerManifest(manifest);
        assertTrue(gameRegistry.getManifest("disabled-game").isPresent(), "Manifest is registered");
        assertFalse(gameRegistry.isGameAvailable("disabled-game"), "Disabled game must not be available");
    }

    @Test
    @DisplayName("Missing provider does not crash registry and gracefully reports unavailable")
    void testMissingProviderGracefulHandling() {
        GameManifest manifestWithUnknownProvider = new GameManifest(
                "future-game",
                "Future Game",
                "A game whose code provider is not installed yet",
                "byteforge",
                true,
                "EXPERIMENT",
                "PUZZLE",
                "future-game-provider-not-found",
                "assets/future",
                List.of("EASY"),
                List.of("SINGLE_PLAYER")
        );

        assertDoesNotThrow(() -> gameRegistry.registerManifest(manifestWithUnknownProvider));
        assertFalse(gameRegistry.isGameAvailable("future-game"), "Game without a provider is gracefully unavailable");
        assertTrue(gameRegistry.getGameProvider("future-game").isEmpty(), "No provider returned for uninstalled game");
    }
}
