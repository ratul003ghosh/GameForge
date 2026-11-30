package com.playverse.api.registry;

import java.util.List;

/**
 * Manifest representation parsed from game.json.
 */
public record GameManifest(
        String id,
        String name,
        String description,
        String worldId,
        boolean enabled,
        String category,
        String gameType,
        String providerId,
        String assetPath,
        List<String> difficultyLevels,
        List<String> supportedModes
) {
    public GameManifest {
        difficultyLevels = difficultyLevels == null ? List.of() : List.copyOf(difficultyLevels);
        supportedModes = supportedModes == null ? List.of() : List.copyOf(supportedModes);
    }
}
