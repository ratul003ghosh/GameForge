package com.playverse.shared.model;

import java.io.Serializable;
import java.util.Objects;

/**
 * Flexible, extensible game type definition.
 * Uses string-based identifiers and dynamic configuration instead of a fixed enum.
 */
public record GameType(
        String id,
        String displayName,
        Kind kind,
        Scoring scoring,
        int minPlayers,
        int maxPlayers,
        String summary
) implements Serializable {

    public enum Kind { PAPER, PHYSICS, STRATEGY, CASUAL, PUZZLE }
    public enum Scoring { WINS, POINTS }

    public static final GameType TIC_TAC_TOE = new GameType("tic-tac-toe", "Tic-Tac-Toe", Kind.PAPER, Scoring.WINS, 2, 2, "Three in a row on graph paper.");
    public static final GameType DOTS_AND_BOXES = new GameType("dots-boxes", "Dots & Boxes", Kind.PAPER, Scoring.POINTS, 2, 4, "Connect dots and close boxes.");
    public static final GameType BINGO = new GameType("bingo", "Bingo", Kind.PAPER, Scoring.WINS, 2, 6, "Call numbers from 1 to 25.");
    public static final GameType DESK_DUEL = new GameType("pen-fight", "Pen Fight", Kind.PHYSICS, Scoring.WINS, 2, 6, "Knock every other pen off the desk.");
    public static final GameType BULLSEYE = new GameType("bullseye", "Bullseye", Kind.PHYSICS, Scoring.POINTS, 2, 6, "Flick your pen onto the target.");

    public boolean isPhysics() {
        return kind == Kind.PHYSICS;
    }

    public String name() {
        if (id == null) return "";
        if ("dots-boxes".equals(id) || "dots-and-boxes".equals(id)) return "DOTS_AND_BOXES";
        if ("pen-fight".equals(id) || "desk-duel".equals(id)) return "DESK_DUEL";
        return id.toUpperCase().replace('-', '_');
    }

    public static java.util.List<GameType> values() {
        return java.util.List.of(TIC_TAC_TOE, DOTS_AND_BOXES, BINGO, BULLSEYE, DESK_DUEL);
    }

    public static GameType parse(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Game type identifier is required");
        }
        String clean = value.trim().toLowerCase().replace('_', '-');
        if (clean.equals("tic-tac-toe")) return TIC_TAC_TOE;
        if (clean.equals("dots-boxes") || clean.equals("dots-and-boxes")) return DOTS_AND_BOXES;
        if (clean.equals("bingo")) return BINGO;
        if (clean.equals("pen-fight") || clean.equals("desk-duel")) return DESK_DUEL;
        if (clean.equals("bullseye")) return BULLSEYE;

        // Dynamic fallback for any newly added game:
        return new GameType(clean, value, Kind.CASUAL, Scoring.WINS, 2, 8, "Dynamic PlayVerse Game");
    }
}
