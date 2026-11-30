package com.playverse.games.common;

import com.fasterxml.jackson.databind.node.ArrayNode;

/**
 * A round whose moves are flicks simulated by the server.
 * After {@link #apply} the pens are in motion; the room's game loop calls {@link #step}
 * many times a second and streams frames until {@link #isMoving()} turns false.
 */
public interface PhysicsRound extends GameRound {

    boolean isMoving();

    /** Advance the simulation by dt seconds. When everything comes to rest the turn is resolved. */
    void step(double dt);

    /** Position and angle of every pen, for an animation frame. */
    ArrayNode frame();

    /** Where pens knocked into each other since the last frame (for sound effects). */
    ArrayNode hits();
}
