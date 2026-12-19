package com.playverse.games.penfight;

import com.playverse.games.common.AiPersonality;
import com.playverse.games.penfight.PenFightScenario.Formation;
import com.playverse.games.penfight.PenFightScenario.Policy;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Deterministic, fairness-checked random scenario generator for Pen Fight.
 * Ensures reproducible scenarios from seeds, avoids recent repeats, and validates
 * that starting pen formations do not overlap or spawn in unfair edge/hole zones.
 */
public final class PenFightScenarioGenerator {

    private record Template(
            String id,
            String title,
            String description,
            String desk,
            String environment,
            String mode,
            Formation formation,
            AiPersonality personality,
            boolean championshipSafe
    ) {
    }

    private static final List<Template> TEMPLATES = List.of(
            new Template("donut-duel", "The Donut Duel",
                    "A balanced classic duel around the central cutout of the Donut Table.",
                    "donut", "donut", "classic", Formation.RING_FORMATION, AiPersonality.AGGRESSIVE, true),
            new Template("school-bench-clash", "School Bench Clash",
                    "Nostalgic wooden school bench standoff in a quiet sunlit classroom.",
                    "bench", "bench", "classic", Formation.PARALLEL_LINEUP, AiPersonality.BALANCED, true),
            new Template("office-executive", "The Executive Desk",
                    "Clean conference tabletop showdown with sharp corner angles.",
                    "office", "office", "classic", Formation.CORNER_CLASH, AiPersonality.PRECISION, true),
            new Template("library-roundtable", "Library Round Table",
                    "Warm common-room circular table where edge control decides everything.",
                    "round", "round", "classic", Formation.BALANCED_CIRCLE, AiPersonality.DEFENSIVE, true),
            new Template("staggered-classic", "Classroom Showdown",
                    "Offset mid-desk duel rewarding bank angles and positional patience.",
                    "bench", "bench", "classic", Formation.STAGGERED_DUEL, AiPersonality.OPPORTUNISTIC, true),
            new Template("frostbite-desk", "Frostbite Desk",
                    "Ultra-low friction ice surface where every flick glides across the board.",
                    "office", "office", "ice", Formation.PARALLEL_LINEUP, AiPersonality.PRECISION, false),
            new Template("messy-study", "Messy Study Desk",
                    "Mugs, tape rolls, and erasers turn the wooden desk into an obstacle course.",
                    "bench", "bench", "messy", Formation.CORNER_CLASH, AiPersonality.OPPORTUNISTIC, false),
            new Template("bounty-ring", "Bounty Ring",
                    "Every knockout and survival bonus counts in this high-stakes round table.",
                    "round", "round", "bounty", Formation.BALANCED_CIRCLE, AiPersonality.AGGRESSIVE, false),
            new Template("closing-perimeter", "Closing Perimeter",
                    "The arena shrinks after every lap of turns—hold the center or fall.",
                    "donut", "donut", "shrinking", Formation.RING_FORMATION, AiPersonality.DEFENSIVE, false)
    );

    private static final List<String> RECENT_IDS = new CopyOnWriteArrayList<>();

    private PenFightScenarioGenerator() {
    }

    public static PenFightScenario generate(Policy policy, Long explicitSeed, String preferredOpponent) {
        long seed = explicitSeed != null ? explicitSeed : new Random().nextLong();
        Random rng = new Random(seed);

        List<Template> eligible = new ArrayList<>();
        for (Template t : TEMPLATES) {
            if (policy == Policy.FREE_PLAY || t.championshipSafe) {
                eligible.add(t);
            }
        }

        // Avoid repeating recent scenarios unless explicit seed was passed
        List<Template> pool = eligible;
        if (explicitSeed == null && !RECENT_IDS.isEmpty()) {
            List<Template> fresh = eligible.stream()
                    .filter(t -> !RECENT_IDS.contains(t.id))
                    .toList();
            if (!fresh.isEmpty()) {
                pool = fresh;
            }
        }

        Template chosen = pool.get(rng.nextInt(pool.size()));
        if (explicitSeed == null) {
            RECENT_IDS.add(chosen.id);
            while (RECENT_IDS.size() > 3) {
                RECENT_IDS.remove(0);
            }
        }

        String opponent = (preferredOpponent != null && !preferredOpponent.isBlank())
                ? preferredOpponent
                : (policy == Policy.CHAMPIONSHIP ? "The Champion" : "Arena Rival");

        return new PenFightScenario(
                seed,
                chosen.id,
                chosen.title,
                chosen.description,
                chosen.desk,
                chosen.environment,
                chosen.mode,
                chosen.formation,
                opponent,
                chosen.personality,
                policy
        );
    }

    /**
     * Builds a deterministic scenario matching explicit user/room settings when manually chosen
     * in Free Play, while preserving a reproducible seed and validated formation.
     */
    public static PenFightScenario fromSettings(String desk, String mode, Long explicitSeed,
                                                String opponentName, AiPersonality personality, Policy policy) {
        long seed = explicitSeed != null ? explicitSeed : new Random().nextLong();
        String safeDesk = (desk == null || desk.isBlank()) ? "office" : desk.toLowerCase();
        String safeMode = (policy == Policy.CHAMPIONSHIP)
                ? "classic"
                : ((mode == null || mode.isBlank()) ? "classic" : mode.toLowerCase());
        Formation formation = ("round".equals(safeDesk) || "donut".equals(safeDesk))
                ? Formation.RING_FORMATION
                : Formation.BALANCED_CIRCLE;
        AiPersonality safePersonality = personality != null ? personality : AiPersonality.BALANCED;
        String safeOpp = (opponentName != null && !opponentName.isBlank()) ? opponentName : "The Champion";

        return new PenFightScenario(
                seed,
                "custom-" + safeDesk + "-" + safeMode,
                titleFor(safeDesk, safeMode),
                "Prepared tabletop duel on the " + safeDesk + " arena (" + safeMode + " rules).",
                safeDesk,
                safeDesk,
                safeMode,
                formation,
                safeOpp,
                safePersonality,
                policy
        );
    }

    private static String titleFor(String desk, String mode) {
        String d = switch (desk) {
            case "bench" -> "School Bench";
            case "round" -> "Round Table";
            case "donut" -> "Donut Table";
            default -> "Office Desk";
        };
        if ("classic".equals(mode)) return d + " Duel";
        String m = Character.toUpperCase(mode.charAt(0)) + mode.substring(1);
        return m + " on " + d;
    }

    /**
     * Computes validated, non-overlapping starting bodies for all players under the scenario.
     */
    public static List<Body> createStartingBodies(PenFightScenario scenario, List<String> playerIds, Random rng) {
        String desk = scenario.desk();
        boolean isRoundDesk = "round".equalsIgnoreCase(desk) || "donut".equalsIgnoreCase(desk);
        double cx = isRoundDesk ? DeskDuelRound.ROUND_RADIUS : DeskDuelRound.WIDTH / 2.0;
        double cy = isRoundDesk ? DeskDuelRound.ROUND_RADIUS : DeskDuelRound.HEIGHT / 2.0;
        double rx = isRoundDesk ? ("donut".equalsIgnoreCase(desk) ? 33.0 : 30.0) : 34.0;
        double ry = isRoundDesk ? ("donut".equalsIgnoreCase(desk) ? 33.0 : 30.0) : 28.0;

        int count = playerIds.size();
        List<Body> bodies = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            String id = playerIds.get(i);
            double x;
            double y;
            double tilt;

            if (!isRoundDesk && scenario.formation() == Formation.PARALLEL_LINEUP && count == 2) {
                x = cx + (i == 0 ? -36.0 : 36.0);
                y = cy;
                tilt = Math.PI / 2.0 + (rng.nextDouble() - 0.5) * 0.25;
            } else if (!isRoundDesk && scenario.formation() == Formation.CORNER_CLASH) {
                double[][] corners = {
                        {cx - 38, cy - 22},
                        {cx + 38, cy + 22},
                        {cx + 38, cy - 22},
                        {cx - 38, cy + 22},
                        {cx, cy - 26},
                        {cx, cy + 26}
                };
                double[] pt = corners[i % corners.length];
                x = pt[0];
                y = pt[1];
                tilt = Math.atan2(cy - y, cx - x) + Math.PI / 2.0 + (rng.nextDouble() - 0.5) * 0.35;
            } else if (!isRoundDesk && scenario.formation() == Formation.STAGGERED_DUEL && count == 2) {
                x = cx + (i == 0 ? -32.0 : 32.0);
                y = cy + (i == 0 ? -16.0 : 16.0);
                tilt = (i == 0 ? 0.35 : Math.PI + 0.35) + (rng.nextDouble() - 0.5) * 0.25;
            } else {
                double baseAngle = -Math.PI / 2.0 + i * (2.0 * Math.PI / count);
                x = cx + Math.cos(baseAngle) * rx;
                y = cy + Math.sin(baseAngle) * ry;
                tilt = baseAngle + Math.PI / 2.0 + (rng.nextDouble() - 0.5) * 0.6;
            }

            // Safety & non-overlap validation
            Body candidate = new Body(id, id, x, y, tilt,
                    AbstractPhysicsRound.PEN_HALF, AbstractPhysicsRound.PEN_RADIUS, 1.0);
            if (!isSafePlacement(candidate, bodies, desk, cx, cy)) {
                double fallbackAngle = -Math.PI / 2.0 + i * (2.0 * Math.PI / count);
                candidate = new Body(
                        id, id,
                        cx + Math.cos(fallbackAngle) * rx,
                        cy + Math.sin(fallbackAngle) * ry,
                        fallbackAngle + Math.PI / 2.0,
                        AbstractPhysicsRound.PEN_HALF, AbstractPhysicsRound.PEN_RADIUS, 1.0
                );
            }
            bodies.add(candidate);
        }

        return bodies;
    }

    private static boolean isSafePlacement(Body candidate, List<Body> existing, String desk, double cx, double cy) {
        double x = candidate.x();
        double y = candidate.y();
        if ("donut".equalsIgnoreCase(desk)) {
            double dist = Math.hypot(x - cx, y - cy);
            if (dist < DeskDuelRound.DONUT_INNER + 8.0 || dist > DeskDuelRound.ROUND_RADIUS - 10.0) {
                return false;
            }
        } else if ("round".equalsIgnoreCase(desk)) {
            double dist = Math.hypot(x - cx, y - cy);
            if (dist > DeskDuelRound.ROUND_RADIUS - 10.0) {
                return false;
            }
        } else {
            if (x < 14.0 || x > DeskDuelRound.WIDTH - 14.0 || y < 14.0 || y > DeskDuelRound.HEIGHT - 14.0) {
                return false;
            }
        }
        // Check minimum separation from existing pens so they don't overlap on spawn
        for (Body other : existing) {
            if (Math.hypot(x - other.x(), y - other.y()) < 22.0) {
                return false;
            }
        }
        return true;
    }
}
