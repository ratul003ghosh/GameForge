package com.playverse.games.penfight;

/**
 * A pen lying on the desk, modelled as a capsule: a line segment of length {@code 2 * halfLength}
 * through its centre at {@code angle}, thickened by {@code radius}. It slides and spins.
 * Units are arbitrary "desk units"; time is in seconds; angles are radians.
 */
public final class Body {

    final String id;
    final String owner;
    double x;
    double y;
    double angle;
    double vx;
    double vy;
    /** Spin, in radians per second. */
    double spin;
    final double halfLength;
    final double radius;
    final double mass;
    /** True once the pen has left the playing area. Out pens no longer move or collide. */
    boolean out;

    public Body(String id, String owner, double x, double y, double angle, double halfLength, double radius, double mass) {
        this.id = id;
        this.owner = owner;
        this.x = x;
        this.y = y;
        this.angle = angle;
        this.halfLength = halfLength;
        this.radius = radius;
        this.mass = mass;
    }

    Body copy() {
        Body b = new Body(id, owner, x, y, angle, halfLength, radius, mass);
        b.vx = vx;
        b.vy = vy;
        b.spin = spin;
        b.out = out;
        return b;
    }

    /** Moment of inertia of a thin rod spinning about its centre. */
    double inertia() {
        double length = 2 * halfLength + 2 * radius;
        return mass * length * length / 12;
    }

    public String id() { return id; }
    public String owner() { return owner; }
    public double x() { return x; }
    public double y() { return y; }
    public double angle() { return angle; }
    public double halfLength() { return halfLength; }
    public double radius() { return radius; }
    public boolean isOut() { return out; }

    public double speed() {
        return Math.hypot(vx, vy);
    }

    public void launch(double vx, double vy) {
        this.vx = vx;
        this.vy = vy;
    }

    /** Points the pen along a direction (Bullseye pens slide tip first). */
    public void pointAlong(double dx, double dy) {
        this.angle = Math.atan2(dy, dx);
    }
}
