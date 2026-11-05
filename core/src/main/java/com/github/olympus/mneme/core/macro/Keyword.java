package com.github.olympus.mneme.core.macro;

import java.util.List;
import java.util.Locale;

public enum Keyword {
    SAY("say <message>", List.of("say Hello!", "say Back in {dimension}"), "say"),
    COMMAND("command <command>", List.of("command time set day", "cmd gamemode creative"), "command", "cmd"),
    ECHO("echo <message>", List.of("echo You are at {x} {y} {z}"), "echo"),
    TOAST("toast <message>", List.of("toast Done in {dimension}"), "toast"),
    SOUND("sound <name> [volume] [pitch]", List.of("sound bell", "sound minecraft:block.anvil.land 1 0.8"), "sound"),
    COPY("copy <text>", List.of("copy {x} {y} {z}"), "copy"),
    WAIT("wait <time> | wait until <test> [for <time>]",
            List.of("wait 20t", "wait 2s", "wait 1.5", "wait until health > 15", "wait until raining for 30s"), "wait"),
    SET("set <name> <value>", List.of("set total 0", "set total total + 1", "set best max(best, count)", "set n += 2"),
            "set"),
    IF("if <test>", List.of("if health < 8\n  say Low health!\nelse\n  echo All good\nend"), "if"),
    ELSE("else", List.of(), "else"),
    REPEAT("repeat <times>", List.of("repeat 3\n  say hi\n  wait 1s\nend"), "repeat"),
    FOR("for <name> from <a> to <b> [step <n>]",
            List.of("for i from 1 to 5\n  echo step {i}\nend", "for i from 10 to 0 step 2\n  echo {i}\nend"), "for"),
    WHILE("while <test>", List.of("while health < 20\n  wait 1s\nend"), "while"),
    BREAK("break", List.of(), "break"),
    CONTINUE("continue", List.of(), "continue"),
    STOP("stop", List.of(), "stop"),
    RUN("run <macro name>", List.of("run Morning routine"), "run"),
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
