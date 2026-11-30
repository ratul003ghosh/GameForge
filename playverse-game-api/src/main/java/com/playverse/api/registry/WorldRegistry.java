package com.playverse.api.registry;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Dynamic registry discovering worlds from resource world.json files.
 */
public class WorldRegistry {
    private static final Logger log = LoggerFactory.getLogger(WorldRegistry.class);
    private final ObjectMapper mapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private final Map<String, WorldManifest> worlds = new ConcurrentHashMap<>();

    public WorldRegistry() {
    }

    public void discoverWorlds() {
        try {
            URL url = getClass().getClassLoader().getResource("worlds");
            if (url != null && "file".equalsIgnoreCase(url.getProtocol())) {
                scanDirectory(Paths.get(url.toURI()));
            }
        } catch (Exception e) {
            log.error("Error discovering worlds from classpath", e);
        }
    }

    /**
     * Loads a world manifest directly.
     */
    public void registerWorld(WorldManifest world) {
        if (world == null || world.id() == null || world.id().isBlank()) {
            throw new IllegalArgumentException("World must have a valid non-empty id");
        }
        worlds.put(world.id().toLowerCase(), world);
        log.info("Registered world '{}' ({}) - enabled={}", world.id(), world.name(), world.enabled());
    }

    /**
     * Loads a world from a JSON input stream.
     */
    public WorldManifest loadFromStream(InputStream is) {
        try {
            WorldManifest manifest = mapper.readValue(is, WorldManifest.class);
            registerWorld(manifest);
            return manifest;
        } catch (Exception e) {
            log.error("Failed to parse world.json from stream", e);
            return null;
        }
    }

    /**
     * Scans a directory for world.json files.
     */
    public void scanDirectory(Path directory) {
        if (!Files.exists(directory) || !Files.isDirectory(directory)) {
            log.warn("World scan directory does not exist: {}", directory);
            return;
        }
        try (Stream<Path> stream = Files.walk(directory, 3)) {
            stream.filter(p -> p.getFileName().toString().equalsIgnoreCase("world.json"))
                    .forEach(this::loadFile);
        } catch (Exception e) {
            log.error("Error scanning world directory: {}", directory, e);
        }
    }

    private void loadFile(Path file) {
        try (InputStream is = Files.newInputStream(file)) {
            loadFromStream(is);
        } catch (Exception e) {
            log.error("Error reading world file: {}", file, e);
        }
    }

    public Optional<WorldManifest> getWorld(String id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(worlds.get(id.toLowerCase()));
    }

    public List<WorldManifest> getAllWorlds() {
        return new ArrayList<>(worlds.values());
    }

    public List<WorldManifest> getEnabledWorlds() {
        return worlds.values().stream()
                .filter(WorldManifest::enabled)
                .sorted(Comparator.comparingInt(WorldManifest::order))
                .collect(Collectors.toList());
    }

    public void clear() {
        worlds.clear();
    }
}
