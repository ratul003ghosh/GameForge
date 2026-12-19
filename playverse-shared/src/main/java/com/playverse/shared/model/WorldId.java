package com.playverse.shared.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.io.Serializable;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Type-safe, validated string identifier for a World.
 * Avoids rigid Java enums to support dynamic extensible worlds.
 */
public final class WorldId implements Serializable, Comparable<WorldId> {
    private static final Pattern VALID_PATTERN = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    private final String value;

    @JsonCreator
    public WorldId(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("WorldId value cannot be null or blank");
        }
        String normalized = value.trim().toLowerCase();
        if (!VALID_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Invalid WorldId format: '" + value + "'. Must be lowercase kebab-case (e.g. 'rewind-row').");
        }
        this.value = normalized;
    }

    public static WorldId of(String value) {
        return new WorldId(value);
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        WorldId worldId = (WorldId) o;
        return Objects.equals(value, worldId.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value);
    }

    @Override
    public String toString() {
        return value;
    }

    @Override
    public int compareTo(WorldId o) {
        return this.value.compareTo(o.value);
    }
}
