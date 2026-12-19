package com.playverse.games.common;

import com.playverse.shared.model.GameType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * A match is a series of rounds of one game. It keeps the running totals and decides when the
 * match is over. Like rounds, it is only used from its room's game-loop thread.
 */
public class Match {

    /** Final or running position of one player. */
    public record Standing(String playerId, String name, int wins, int points, int place) {
    }

    private final GameType type;
    private final List<String> seats;
    private final Map<String, String> names;
    private final int totalRounds;
    private final Random random;
    private final Instant startedAt = Instant.now();
    private final Map<String, Integer> wins = new LinkedHashMap<>();
    private final Map<String, Integer> points = new LinkedHashMap<>();
    private int roundNumber;
    private GameRound round;
    private RoundOutcome lastOutcome;

    private final Map<String, Object> props;

    public Match(GameType type, List<String> seats, Map<String, String> names, int totalRounds, Random random) {
        this(type, seats, names, totalRounds, random, Map.of());
    }

    public Match(GameType type, List<String> seats, Map<String, String> names, int totalRounds, Random random, Map<String, Object> props) {
        if (seats.size() < type.minPlayers() || seats.size() > type.maxPlayers()) {
            throw new IllegalArgumentException(type.displayName() + " needs " + type.minPlayers()
                    + (type.minPlayers() == type.maxPlayers() ? "" : " to " + type.maxPlayers()) + " players");
        }
        this.type = type;
        this.seats = List.copyOf(seats);
        this.names = Map.copyOf(names);
        this.totalRounds = Math.max(1, totalRounds);
        this.random = random;
        this.props = props == null ? Map.of() : Map.copyOf(props);
        seats.forEach(s -> {
            wins.put(s, 0);
            points.put(s, 0);
        });
    }

    /** Starts the next round. The first seat rotates every round so nobody always goes first. */
    public GameRound startNextRound() {
        roundNumber++;
        List<String> order = new ArrayList<>(seats);
        java.util.Collections.rotate(order, -((roundNumber - 1) % order.size()));
        round = GameRoundFactory.create(type, new RoundContext(order, names, random, props));
        lastOutcome = null;
        return round;
    }

    /** Adds the finished round to the totals. */
    public void recordRound(RoundOutcome outcome) {
        lastOutcome = outcome;
        for (String winner : outcome.winners()) {
            wins.merge(winner, 1, Integer::sum);
        }
        outcome.points().forEach((player, pts) -> points.merge(player, pts, Integer::sum));
    }

    public boolean isFinished() {
        if (roundNumber >= totalRounds) {
            return true;
        }
        if (type.scoring() == GameType.Scoring.WINS) {
            int needed = totalRounds / 2 + 1;
            return wins.values().stream().anyMatch(w -> w >= needed);
        }
        return false;
    }

    public List<Standing> standings() {
        Comparator<String> order = type.scoring() == GameType.Scoring.WINS
                ? Comparator.<String>comparingInt(wins::get).thenComparingInt(points::get).reversed()
                : Comparator.<String>comparingInt(points::get).thenComparingInt(wins::get).reversed();
        List<String> sorted = new ArrayList<>(seats);
        sorted.sort(order);
        List<Standing> result = new ArrayList<>();
        int place = 0;
        String previous = null;
        for (int i = 0; i < sorted.size(); i++) {
            String id = sorted.get(i);
            if (previous == null || order.compare(previous, id) != 0) {
                place = i + 1;
            }
            result.add(new Standing(id, names.get(id), wins.get(id), points.get(id), place));
            previous = id;
        }
        return result;
    }

    public List<String> winners() {
        return standings().stream().filter(s -> s.place() == 1).map(Standing::playerId).toList();
    }

    public GameType type() { return type; }
    public List<String> seats() { return seats; }
    public int roundNumber() { return roundNumber; }
    public int totalRounds() { return totalRounds; }
    public GameRound round() { return round; }
    public RoundOutcome lastOutcome() { return lastOutcome; }
    public Instant startedAt() { return startedAt; }
    public Map<String, Integer> wins() { return wins; }
    public Map<String, Integer> points() { return points; }
}
