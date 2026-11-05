package com.github.olympus.mneme.core.macro;

import java.util.List;

public final class Variables {
    public static final List<String> GAME = List.of("x", "y", "z", "dimension", "player", "health", "food", "armor",
            "air", "level", "gamemode", "time", "day", "raining", "thundering", "sneaking", "sprinting", "flying",
            "swimming", "underwater", "riding", "yaw", "pitch", "held", "held_count", "offhand", "free_slots",
            "players", "server");

    public static final List<String> FUNCTIONS = List.of("count(item)", "random(a, b)", "min(a, b)", "max(a, b)",
            "abs(n)", "round(n)", "floor(n)", "ceil(n)", "len(text)", "lower(text)", "upper(text)",
            "contains(text, part)", "num(text)");

    private Variables() {
    }
}
