package com.playverse.shared.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.io.Serializable;
import java.util.Objects;

/**
 * Validated identifier for a Player or session.
 */
public final class PlayerId implements Serializable, Comparable<PlayerId> {
    private final String value;

    @JsonCreator
    public PlayerId(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("PlayerId cannot be null or blank");
        }
        this.value = value.trim();
    }

    public static PlayerId of(String value) {
        return new PlayerId(value);
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PlayerId playerId = (PlayerId) o;
        return Objects.equals(value, playerId.value);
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
    public int compareTo(PlayerId o) {
        return this.value.compareTo(o.value);
    }
}
