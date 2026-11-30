package com.playverse.games.common;

/** Thrown when a move breaks the rules. The message is shown to the player. */
public class IllegalMoveException extends RuntimeException {

    public IllegalMoveException(String message) {
        super(message);
    }
}
