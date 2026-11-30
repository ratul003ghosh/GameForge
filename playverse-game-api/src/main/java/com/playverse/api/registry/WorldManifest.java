package com.playverse.api.registry;

import java.util.List;

/**
 * Manifest representation parsed from world.json.
 */
public record WorldManifest(
        String id,
        String name,
        String subtitle,
        String description,
        boolean enabled,
        int order,
        String entryScene,
        String assetPath,
        List<String> gameIds
) {
    public WorldManifest {
        gameIds = gameIds == null ? List.of() : List.copyOf(gameIds);
    }
}
