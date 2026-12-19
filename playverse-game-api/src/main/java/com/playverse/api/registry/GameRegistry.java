package com.playverse.api.registry;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.playverse.api.GameProvider;
import com.playverse.api.MiniGame;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Dynamic registry discovering game manifests and matching them to GameProviders via Java ServiceLoader.
 */
public class GameRegistry {
    private static final Logger log = LoggerFactory.getLogger(GameRegistry.class);
    private final ObjectMapper mapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private final Map<String, GameManifest> manifests = new ConcurrentHashMap<>();
    private final Map<String, GameProvider> providers = new ConcurrentHashMap<>();

    public GameRegistry() {
        discoverProviders();
    }

    /**
     * Discovers all GameProvider implementations available on classpath via Java ServiceLoader.
     */
    public synchronized void discoverProviders() {
        ServiceLoader<GameProvider> loader = ServiceLoader.load(GameProvider.class);
        for (GameProvider provider : loader) {
            providers.put(provider.getProviderId().toLowerCase(), provider);
            log.info("Discovered GameProvider: '{}' [{}]", provider.getProviderId(), provider.getDisplayName());
        }
    }

    public void discover() {
        discoverProviders();
        try {
            java.net.URL url = getClass().getClassLoader().getResource("games");
            if (url != null && "file".equalsIgnoreCase(url.getProtocol())) {
                scanDirectory(java.nio.file.Paths.get(url.toURI()));
            }
        } catch (Exception e) {
            log.error("Error discovering games from classpath", e);
        }
    }

    public boolean isGameAvailable(String gameId) {
        return getManifest(gameId)
                .map(m -> m.enabled() && hasProvider(m.providerId()))
                .orElse(false);
    }

    public Optional<GameProvider> getGameProvider(String gameId) {
        return getManifest(gameId)
                .map(GameManifest::providerId)
                .flatMap(this::getProvider);
    }

    /**
     * Manually registers a provider instance (useful for runtime plugins and testing).
     */
    public void registerProvider(GameProvider provider) {
        if (provider != null && provider.getProviderId() != null) {
            providers.put(provider.getProviderId().toLowerCase(), provider);
            log.info("Explicitly registered GameProvider: '{}'", provider.getProviderId());
        }
    }

    /**
     * Registers a GameManifest.
     */
    public void registerManifest(GameManifest manifest) {
        if (manifest == null || manifest.id() == null || manifest.id().isBlank()) {
            throw new IllegalArgumentException("Game manifest must have a non-empty id");
        }
        manifests.put(manifest.id().toLowerCase(), manifest);
        log.info("Registered GameManifest: '{}' (World: {}, Provider: {}, Enabled: {})",
                manifest.id(), manifest.worldId(), manifest.providerId(), manifest.enabled());
    }

    /**
     * Parses and registers a game manifest from an InputStream.
     */
    public GameManifest loadManifestFromStream(InputStream is) {
        try {
            GameManifest manifest = mapper.readValue(is, GameManifest.class);
            registerManifest(manifest);
            return manifest;
        } catch (Exception e) {
            log.error("Failed to parse game.json from stream", e);
            return null;
        }
    }

    /**
     * Scans a directory recursively for game.json files.
     */
    public void scanDirectory(Path directory) {
        if (!Files.exists(directory) || !Files.isDirectory(directory)) {
            log.warn("Game scan directory does not exist: {}", directory);
            return;
        }
        try (Stream<Path> stream = Files.walk(directory, 4)) {
            stream.filter(p -> p.getFileName().toString().equalsIgnoreCase("game.json"))
                    .forEach(this::loadFile);
        } catch (Exception e) {
            log.error("Error scanning game directory: {}", directory, e);
        }
    }

    private void loadFile(Path file) {
        try (InputStream is = Files.newInputStream(file)) {
            loadManifestFromStream(is);
        } catch (Exception e) {
            log.error("Error reading game file: {}", file, e);
        }
    }

    /**
     * Returns all enabled and fully operational games that have an active registered GameProvider.
     */
    public List<GameManifest> getAvailableGames() {
        return manifests.values().stream()
                .filter(GameManifest::enabled)
                .filter(m -> {
                    boolean hasProvider = hasProvider(m.providerId());
                    if (!hasProvider) {
                        log.warn("Game '{}' is enabled but its provider '{}' is not installed or available.",
                                m.id(), m.providerId());
                    }
                    return hasProvider;
                })
                .collect(Collectors.toList());
    }

    /**
     * Returns all games belonging to a specific world.
     */
    public List<GameManifest> getGamesByWorld(String worldId) {
        if (worldId == null) return List.of();
        return manifests.values().stream()
                .filter(GameManifest::enabled)
                .filter(m -> worldId.equalsIgnoreCase(m.worldId()))
                .filter(m -> hasProvider(m.providerId()))
                .collect(Collectors.toList());
    }

    public Optional<GameManifest> getManifest(String id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(manifests.get(id.toLowerCase()));
    }

    public Optional<GameProvider> getProvider(String providerId) {
        if (providerId == null) return Optional.empty();
        return Optional.ofNullable(providers.get(providerId.toLowerCase()));
    }

    public boolean hasProvider(String providerId) {
        return providerId != null && providers.containsKey(providerId.toLowerCase());
    }

    /**
     * Creates a fresh MiniGame instance for the given gameId without hardcoded switch statements.
     */
    public Optional<MiniGame> createGameInstance(String gameId) {
        Optional<GameManifest> manifestOpt = getManifest(gameId);
        if (manifestOpt.isEmpty()) {
            log.warn("Cannot create game: manifest for '{}' not found", gameId);
            return Optional.empty();
        }
        GameManifest manifest = manifestOpt.get();
        if (!manifest.enabled()) {
            log.warn("Cannot create game: '{}' is disabled", gameId);
            return Optional.empty();
        }
        Optional<GameProvider> providerOpt = getProvider(manifest.providerId());
        if (providerOpt.isEmpty()) {
            log.warn("Cannot create game: provider '{}' for game '{}' not available",
                    manifest.providerId(), gameId);
            return Optional.empty();
        }
        return Optional.of(providerOpt.get().createGame());
    }

    public List<GameManifest> getAllManifests() {
        return new ArrayList<>(manifests.values());
    }

    public Map<String, GameProvider> getAllProviders() {
        return Collections.unmodifiableMap(providers);
    }

    public void clear() {
        manifests.clear();
    }
}
