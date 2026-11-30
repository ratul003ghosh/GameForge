package com.playverse.games.common;

/**
 * A player's action. Each game accepts exactly one kind of move.
 */
public sealed interface Move permits Move.Cell, Move.Line, Move.Call, Move.Flick {

    /** Tic-Tac-Toe: mark the cell 0..8 (row-major). */
    record Cell(int index) implements Move {
    }

    /** Dots & Boxes: draw a horizontal ('H') or vertical ('V') line. */
    record Line(char orient, int index) implements Move {
        public Line {
            orient = Character.toUpperCase(orient);
        }
    }

    /** Bingo: call a number 1..25. */
    record Call(int number) implements Move {
    }

    /** Physics games: launch your pen with this velocity (world units per second). */
    record Flick(double vx, double vy) implements Move {
    }
}
