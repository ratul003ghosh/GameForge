package com.playverse.games.common;

import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * What a round needs to know about the match it belongs to.
 *
 * @param playerIds seat order for this round; the first player moves first
 * @param names     display names, used in event messages
 * @param random    random source owned by the room thread
 * @param props     optional match settings (mode, desk, teams, difficulty)
 */
public record RoundContext(List<String> playerIds, Map<String, String> names, Random random, Map<String, Object> props) {

    public RoundContext {
        playerIds = List.copyOf(playerIds);
        names = Map.copyOf(names);
        props = props == null ? Map.of() : Map.copyOf(props);
    }

    public RoundContext(List<String> playerIds, Map<String, String> names, Random random) {
        this(playerIds, names, random, Map.of());
    }

    public String name(String playerId) {
        return names.getOrDefault(playerId, "Someone");
    }

    @SuppressWarnings("unchecked")
    public <T> T prop(String key, T fallback) {
        Object v = props.get(key);
        return v != null ? (T) v : fallback;
    }
}
