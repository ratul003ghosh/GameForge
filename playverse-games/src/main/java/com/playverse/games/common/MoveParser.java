package com.playverse.games.common;

import com.fasterxml.jackson.databind.JsonNode;
import com.playverse.shared.model.GameType;

/**
 * Turns the JSON sent by a client into a typed {@link Move} for the given game.
 */
public final class MoveParser {

    private MoveParser() {
    }

    public static Move parseMove(GameType game, JsonNode move) {
        if (move == null || !move.isObject()) {
            throw new IllegalMoveException("The move is missing");
        }
        String id = game != null ? game.id() : "";
        return switch (id) {
            case "tic-tac-toe" -> new Move.Cell(requireInt(move, "cell"));
            case "dots-boxes", "dots-and-boxes" -> {
                String orient = move.path("orient").asText("");
                if (!orient.equalsIgnoreCase("H") && !orient.equalsIgnoreCase("V")) {
                    throw new IllegalMoveException("A line must be horizontal (H) or vertical (V)");
                }
                yield new Move.Line(orient.charAt(0), requireInt(move, "index"));
            }
            case "bingo" -> new Move.Call(requireInt(move, "number"));
            case "bullseye", "pen-fight", "desk-duel" ->
                throw new IllegalMoveException("Use FLICK to move in this game");
            default -> throw new IllegalMoveException("Unsupported move for game: " + id);
        };
    }

    public static Move parseFlick(JsonNode msg) {
        if (!msg.path("vx").isNumber() || !msg.path("vy").isNumber()) {
            throw new IllegalMoveException("A flick needs vx and vy");
        }
        double vx = msg.get("vx").asDouble();
        double vy = msg.get("vy").asDouble();
        if (!Double.isFinite(vx) || !Double.isFinite(vy)) {
            throw new IllegalMoveException("A flick needs real numbers");
        }
        return new Move.Flick(vx, vy);
    }

    private static int requireInt(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.canConvertToInt()) {
            throw new IllegalMoveException("The move needs a whole number in \"" + field + "\"");
        }
        return value.asInt();
    }
}
