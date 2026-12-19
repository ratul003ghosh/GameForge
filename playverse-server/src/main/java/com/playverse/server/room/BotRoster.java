package com.playverse.server.room;

import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

/** Names and ink colours for computer players, and colour validation for people. */
public final class BotRoster {

    /** The pen inks players can choose from. */
    public static final List<String> INKS = List.of(
            "#1F4FD1", // ballpoint blue
            "#D7263D", // red pen
            "#13896F", // green ink
            "#7B3FD1", // violet
            "#E07A12", // orange
            "#0E7C9A", // teal
            "#C2187A", // magenta
            "#3D4A5C"  // graphite
    );

    private static final List<String> NAMES = List.of(
            "Ruler Rumi", "Eraser Emon", "Sharpener Sami", "Stapler Stella", "Crayon Kai",
            "Marker Mira", "Compass Nila", "Glue Stick Gus", "Highlighter Hana", "Protractor Pia");

    private static final Pattern HEX = Pattern.compile("^#[0-9a-fA-F]{6}$");

    private BotRoster() {
    }

    public static String pickName(Set<String> taken, Random random) {
        List<String> free = NAMES.stream().filter(n -> !taken.contains(n)).toList();
        if (free.isEmpty()) {
            return "Bot " + (taken.size() + 1);
        }
        return free.get(random.nextInt(free.size()));
    }

    public static String pickColor(Set<String> taken, Random random) {
        List<String> free = INKS.stream().filter(c -> !taken.contains(c.toUpperCase())).toList();
        List<String> pool = free.isEmpty() ? INKS : free;
        return pool.get(random.nextInt(pool.size()));
    }

    public static String sanitiseColor(String color) {
        return color != null && HEX.matcher(color).matches() ? color.toUpperCase() : INKS.get(0);
    }
}
