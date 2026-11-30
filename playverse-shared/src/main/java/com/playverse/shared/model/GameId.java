package com.playverse.shared.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.io.Serializable;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Type-safe, validated string identifier for a Game.
 * Avoids rigid Java enums to support dynamic extensible games.
 */
public final class GameId implements Serializable, Comparable<GameId> {
    private static final Pattern VALID_PATTERN = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    private final String value;

    @JsonCreator
    public GameId(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("GameId value cannot be null or blank");
        }
        String normalized = value.trim().toLowerCase();
        if (!VALID_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Invalid GameId format: '" + value + "'. Must be lowercase kebab-case (e.g. 'pen-fight').");
        }
        this.value = normalized;
    }

    public static GameId of(String value) {
        return new GameId(value);
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        GameId gameId = (GameId) o;
        return Objects.equals(value, gameId.value);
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
    public int compareTo(GameId o) {
        return this.value.compareTo(o.value);
    }
}
