package com.playverse.games.common;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Shared plumbing for every round: seats, names, events and turn checks. */
public abstract class AbstractRound implements GameRound {

    protected static final JsonNodeFactory JSON = JsonNodeFactory.instance;

    protected final List<String> players;
    protected final Map<String, String> names;
    protected final List<GameEvent> events = new ArrayList<>();
    protected RoundOutcome outcome;

    protected AbstractRound(RoundContext context) {
        this.players = context.playerIds();
        this.names = context.names();
    }

    /** Copy constructor used by {@link #copy()}. Events are not copied. */
    protected AbstractRound(AbstractRound other) {
        this.players = other.players;
        this.names = other.names;
        this.outcome = other.outcome;
    }

    @Override
    public List<String> players() {
        return players;
    }

    @Override
    public boolean isOver() {
        return outcome != null;
    }

    @Override
    public RoundOutcome outcome() {
        return outcome;
    }

    @Override
    public List<GameEvent> drainEvents() {
        List<GameEvent> drained = List.copyOf(events);
        events.clear();
        return drained;
    }

    protected String name(String playerId) {
        return names.getOrDefault(playerId, "Someone");
    }

    protected int seatOf(String playerId) {
        return players.indexOf(playerId);
    }

    protected void event(String kind, String text, String playerId) {
        events.add(new GameEvent(kind, text, playerId));
    }

    /** Rejects the move unless the round is running and it is this player's turn. */
    protected void requireTurn(String playerId) {
        if (isOver()) {
            throw new IllegalMoveException("This round is already over");
        }
        if (!playerId.equals(currentPlayer())) {
            throw new IllegalMoveException("It's not your turn");
        }
    }

    protected static ArrayNode intArray(int[] values) {
        ArrayNode array = JSON.arrayNode();
        for (int value : values) {
            array.add(value);
        }
        return array;
    }

    /** Converts seat indexes (-1 = empty) into player ids (null = empty) for the client. */
    protected ArrayNode ownersArray(int[] seats) {
        ArrayNode array = JSON.arrayNode();
        for (int seat : seats) {
            if (seat < 0) {
                array.addNull();
            } else {
                array.add(players.get(seat));
            }
        }
        return array;
    }

    protected ObjectNode baseView() {
        ObjectNode view = JSON.objectNode();
        view.put("current", currentPlayer());
        return view;
    }
}
