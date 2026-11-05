package com.github.olympus.mneme.core.macro;

import java.util.List;
import java.util.Locale;

public enum Keyword {
    SAY("say <message>", List.of("say Hello!", "say Back in {dimension}"), "say"),
    COMMAND("command <command>", List.of("command time set day", "cmd gamemode creative"), "command", "cmd"),
    ECHO("echo <message>", List.of("echo You are at {x} {y} {z}"), "echo"),
    TOAST("toast <message>", List.of("toast Done in {dimension}"), "toast"),
    SOUND("sound <name> [volume] [pitch]", List.of("sound bell", "sound minecraft:block.anvil.land 1 0.8"), "sound"),
    WAIT("wait <time>", List.of("wait 20t", "wait 2s", "wait 1.5"), "wait"),
    REPEAT("repeat <times>", List.of("repeat 3\n  say hi\n  wait 1s\nend"), "repeat"),
    END("end", List.of(), "end");

    private final String usage;
    private final List<String> examples;
    private final List<String> words;

    Keyword(String usage, List<String> examples, String... words) {
        this.usage = usage;
        this.examples = examples;
        this.words = List.of(words);
    }

    public String usage() {
        return usage;
    }

    public List<String> examples() {
        return examples;
    }

    public String word() {
        return words.get(0);
    }

    public List<String> aliases() {
        return words.subList(1, words.size());
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Keyword of(String word) {
        for (Keyword keyword : values()) {
            if (keyword.words.contains(word)) {
                return keyword;
            }
        }
        return null;
    }
}
