package com.playverse.games.penfight;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * A tiny deterministic 2D physics engine for pens on a desk:
 * constant sliding friction, pens as capsules that knock each other and spin,
 * and an edge (a rectangle or a round table) beyond which a pen falls off.
 *
 * <p>Not thread-safe. The live world is stepped by the room's game-loop thread;
 * bots simulate their candidate shots on {@link #copy() copies} in the AI pool.
 */
public final class PhysicsWorld {

    /** Sliding friction as a constant deceleration (units / s^2). */
    public static final double FRICTION = 55;
    /** Spin slows down by this much every second (radians / s^2), plus a little drag. */
    public static final double SPIN_FRICTION = 7;
    /** Bounciness of pen-to-pen hits (1 = perfectly elastic). */
    public static final double RESTITUTION = 0.82;
    /** How much pens grip each other when they rub sideways during a hit. */
    public static final double GRIP = 0.18;
    /** Below this speed a pen is considered at rest. */
    public static final double REST_SPEED = 0.6;
    /** Fixed simulation step. */
    public static final double DT = 1.0 / 120.0;

    /** A knock between two pens, kept so the clients can play a sound where it happened. */
    public record Hit(double x, double y, double strength) { }

    private final List<Body> bodies = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    private double minX;
    private double minY;
    private double maxX;
    private double maxY;
    private final boolean round;
    private double innerRadius;
    private double friction = FRICTION;
    private double spinFriction = SPIN_FRICTION;

    /** A rectangular desk. */
    public PhysicsWorld(double minX, double minY, double maxX, double maxY) {
        this(minX, minY, maxX, maxY, false, 0);
    }

    private PhysicsWorld(double minX, double minY, double maxX, double maxY, boolean round) {
        this(minX, minY, maxX, maxY, round, 0);
    }

    private PhysicsWorld(double minX, double minY, double maxX, double maxY, boolean round, double innerRadius) {
        this.minX = minX;
        this.minY = minY;
        this.maxX = maxX;
        this.maxY = maxY;
        this.round = round;
        this.innerRadius = innerRadius;
    }

    /** A round table of the given radius, centred at (radius, radius). */
    public static PhysicsWorld roundTable(double radius) {
        return new PhysicsWorld(0, 0, 2 * radius, 2 * radius, true, 0);
    }

    /** A donut table with a center hole of radius {@code innerRadius}. */
    public static PhysicsWorld donutTable(double radius, double innerRadius) {
        return new PhysicsWorld(0, 0, 2 * radius, 2 * radius, true, innerRadius);
    }

    public void setFriction(double friction, double spinFriction) {
        this.friction = friction;
        this.spinFriction = spinFriction;
    }

    public double innerRadius() {
        return innerRadius;
    }

    public void shrink(double factor) {
        double cx = (minX + maxX) / 2;
        double cy = (minY + maxY) / 2;
        double hw = (maxX - minX) / 2 * factor;
        double hh = (maxY - minY) / 2 * factor;
        this.minX = cx - hw;
        this.maxX = cx + hw;
        this.minY = cy - hh;
        this.maxY = cy + hh;
        if (innerRadius > 0) innerRadius = Math.max(10, innerRadius * 0.96);
    }

    public PhysicsWorld copy() {
        PhysicsWorld world = new PhysicsWorld(minX, minY, maxX, maxY, round, innerRadius);
        world.friction = this.friction;
        world.spinFriction = this.spinFriction;
        for (Body body : bodies) {
            world.bodies.add(body.copy());
        }
        return world;
    }

    public void add(Body body) {
        bodies.add(body);
    }

    public void remove(Body body) {
        bodies.remove(body);
    }

    public List<Body> bodies() {
        return Collections.unmodifiableList(bodies);
    }

    public Body find(String id) {
        for (Body body : bodies) {
            if (body.id.equals(id)) {
                return body;
            }
        }
        return null;
    }

    public boolean isMoving() {
        for (Body body : bodies) {
            if (!body.out && (body.speed() > REST_SPEED || Math.abs(body.spin) > 0.25)) {
                return true;
            }
        }
        return false;
    }

    /** Hits since the last call, then forgets them. */
    public List<Hit> drainHits() {
        List<Hit> copy = List.copyOf(hits);
        hits.clear();
        return copy;
    }

    /**
     * Advances the world by {@code dt} seconds using fixed sub-steps.
     *
     * @param onFall called once for every pen that leaves the playing area during this step
     */
    public void step(double dt, Consumer<Body> onFall) {
        int steps = Math.max(1, (int) Math.round(dt / DT));
        for (int i = 0; i < steps; i++) {
            integrate(DT, onFall);
            collide();
        }
    }

    /** Runs the simulation until everything stops (or a safety limit is hit). Used by bots. */
    public void settle(Consumer<Body> onFall) {
        double elapsed = 0;
        while (isMoving() && elapsed < 20) {
            integrate(DT, onFall);
            collide();
            elapsed += DT;
        }
        stopAll();
        hits.clear();
    }

    public void stopAll() {
        for (Body body : bodies) {
            body.vx = 0;
            body.vy = 0;
            body.spin = 0;
        }
    }

    /** True while (x, y) is on the desk. */
    public boolean contains(double x, double y) {
        if (round) {
            double r = (maxX - minX) / 2;
            double cx = minX + r;
            double cy = minY + r;
            double dist = Math.hypot(x - cx, y - cy);
            if (innerRadius > 0 && dist < innerRadius) {
                return false; // Pen slipped into the center donut hole!
            }
            return dist <= r;
        }
        return x >= minX && x <= maxX && y >= minY && y <= maxY;
    }

    private void integrate(double dt, Consumer<Body> onFall) {
        for (Body body : bodies) {
            if (body.out) {
                continue;
            }
            double speed = body.speed();
            if (speed <= REST_SPEED) {
                body.vx = 0;
                body.vy = 0;
            } else {
                double newSpeed = Math.max(0, speed - friction * dt);
                double scale = newSpeed / speed;
                body.vx *= scale;
                body.vy *= scale;
                body.x += body.vx * dt;
                body.y += body.vy * dt;
            }
            if (Math.abs(body.spin) > 0.25) {
                double slower = Math.abs(body.spin) - (spinFriction + Math.abs(body.spin) * 1.2) * dt;
                body.spin = Math.copySign(Math.max(0, slower), body.spin);
                body.angle += body.spin * dt;
            } else {
                body.spin = 0;
            }
            if (!contains(body.x, body.y)) {
                body.out = true;
                body.vx = 0;
                body.vy = 0;
                body.spin = 0;
                onFall.accept(body);
            }
        }
    }

    private void collide() {
        for (int i = 0; i < bodies.size(); i++) {
            Body a = bodies.get(i);
            if (a.out) continue;
            for (int j = i + 1; j < bodies.size(); j++) {
                Body b = bodies.get(j);
                if (b.out) continue;
                double reach = a.halfLength + a.radius + b.halfLength + b.radius;
                if (Math.abs(b.x - a.x) > reach || Math.abs(b.y - a.y) > reach) {
                    continue;
                }
                resolve(a, b);
            }
        }
    }

    /** Capsule-capsule contact: find the closest points of the two pen axes and push them apart. */
    private void resolve(Body a, Body b) {
        double[] pa = closestPoints(a, b);
        double ax = pa[0], ay = pa[1], bx = pa[2], by = pa[3];
        double dx = bx - ax;
        double dy = by - ay;
        double minDist = a.radius + b.radius;
        double distSq = dx * dx + dy * dy;
        if (distSq >= minDist * minDist) {
            return;
        }
        double dist = Math.sqrt(distSq);
        double nx;
        double ny;
        if (dist < 1e-9) {
            // Axes cross exactly: push along the line between the centres.
            double cx = b.x - a.x;
            double cy = b.y - a.y;
            double c = Math.hypot(cx, cy);
            nx = c < 1e-9 ? 1 : cx / c;
            ny = c < 1e-9 ? 0 : cy / c;
        } else {
            nx = dx / dist;
            ny = dy / dist;
        }

        // Separate the pens so they no longer overlap.
        double overlap = minDist - dist;
        double invA = 1 / a.mass;
        double invB = 1 / b.mass;
        double share = overlap / (invA + invB);
        a.x -= nx * share * invA;
        a.y -= ny * share * invA;
        b.x += nx * share * invB;
        b.y += ny * share * invB;

        // Contact point and lever arms from each centre.
        double px = (ax + bx) / 2;
        double py = (ay + by) / 2;
        double rax = px - a.x, ray = py - a.y;
        double rbx = px - b.x, rby = py - b.y;
        double vax = a.vx - a.spin * ray, vay = a.vy + a.spin * rax;
        double vbx = b.vx - b.spin * rby, vby = b.vy + b.spin * rbx;
        double rvx = vbx - vax, rvy = vby - vay;
        double along = rvx * nx + rvy * ny;
        if (along > 0) {
            return; // already separating
        }
        double ia = a.inertia(), ib = b.inertia();
        double raN = rax * ny - ray * nx;
        double rbN = rbx * ny - rby * nx;
        double k = invA + invB + raN * raN / ia + rbN * rbN / ib;
        double impulse = -(1 + RESTITUTION) * along / k;
        apply(a, b, nx, ny, impulse, rax, ray, rbx, rby);

        // A little sideways grip makes glancing hits spin the pens.
        double tx = rvx - along * nx, ty = rvy - along * ny;
        double tl = Math.hypot(tx, ty);
        if (tl > 1e-6) {
            tx /= tl;
            ty /= tl;
            double raT = rax * ty - ray * tx;
            double rbT = rbx * ty - rby * tx;
            double kt = invA + invB + raT * raT / ia + rbT * rbT / ib;
            double friction = Math.min(tl / kt, GRIP * impulse);
            apply(a, b, tx, ty, friction, rax, ray, rbx, rby);
        }

        if (-along > 6) {
            hits.add(new Hit(px, py, Math.min(1, -along / 110)));
        }
    }

    private static void apply(Body a, Body b, double nx, double ny, double j, double rax, double ray, double rbx, double rby) {
        a.vx -= j * nx / a.mass;
        a.vy -= j * ny / a.mass;
        a.spin -= (rax * ny - ray * nx) * j / a.inertia();
        b.vx += j * nx / b.mass;
        b.vy += j * ny / b.mass;
        b.spin += (rbx * ny - rby * nx) * j / b.inertia();
    }

    /** Closest points between the axes of two pens: {ax, ay, bx, by}. */
    static double[] closestPoints(Body a, Body b) {
        double ux = Math.cos(a.angle) * a.halfLength, uy = Math.sin(a.angle) * a.halfLength;
        double vx = Math.cos(b.angle) * b.halfLength, vy = Math.sin(b.angle) * b.halfLength;
        double p1x = a.x - ux, p1y = a.y - uy;
        double p2x = b.x - vx, p2y = b.y - vy;
        double d1x = 2 * ux, d1y = 2 * uy;
        double d2x = 2 * vx, d2y = 2 * vy;
        double rx = p1x - p2x, ry = p1y - p2y;
        double aa = d1x * d1x + d1y * d1y;
        double e = d2x * d2x + d2y * d2y;
        double f = d2x * rx + d2y * ry;
        double c = d1x * rx + d1y * ry;
        double bb = d1x * d2x + d1y * d2y;
        double denom = aa * e - bb * bb;
        double s = denom > 1e-9 ? clamp((bb * f - c * e) / denom) : 0;
        double t = (bb * s + f) / e;
        if (t < 0) {
            t = 0;
            s = clamp(-c / aa);
        } else if (t > 1) {
            t = 1;
            s = clamp((bb - c) / aa);
        }
        return new double[]{p1x + d1x * s, p1y + d1y * s, p2x + d2x * t, p2y + d2y * t};
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    public double minX() { return minX; }
    public double minY() { return minY; }
    public double maxX() { return maxX; }
    public double maxY() { return maxY; }
    public boolean isRound() { return round; }

    /** Speed needed for a pen to slide exactly {@code distance} before friction stops it. */
    public static double speedForDistance(double distance) {
        return Math.sqrt(2 * FRICTION * Math.max(0, distance));
    }
}
