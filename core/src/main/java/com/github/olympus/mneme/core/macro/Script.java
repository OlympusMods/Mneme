package com.github.olympus.mneme.core.macro;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Script {
    public static final int MAX_REPEAT = 1000;

    private static final Pattern FOR = Pattern.compile(
            "^([A-Za-z_][A-Za-z0-9_]*)\\s+from\\s+(.+?)\\s+to\\s+(.+?)(?:\\s+step\\s+(.+))?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern WAIT_UNTIL = Pattern.compile("^until\\s+(.+?)(?:\\s+for\\s+(\\S+))?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern NAME = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");
    private static final Pattern SET = Pattern.compile("^([A-Za-z_][A-Za-z0-9_]*)\\s*([-+*/%]?=)?\\s*(.*)$");

    private static final class Open {
        final Keyword kind;
        final int line;
        int times;
        String name;
        Expr from;
        Expr to;
        Expr step;
        Expr test;
        final List<Step> body = new ArrayList<>();
        List<Step> otherwise;
        boolean inElse;

        Open(Keyword kind, int line) {
            this.kind = kind;
            this.line = line;
        }

        List<Step> target() {
            return inElse ? otherwise : body;
        }

        boolean loop() {
            return kind == Keyword.REPEAT || kind == Keyword.FOR || kind == Keyword.WHILE;
        }

        Step build() {
            return switch (kind) {
                case REPEAT -> new Step.Repeat(times, body);
                case FOR -> new Step.For(name, from, to, step, body);
                case WHILE -> new Step.While(test, body);
                default -> new Step.If(test, body, otherwise == null ? List.of() : otherwise);
            };
        }
    }

    private final List<Step> steps;
    private final List<ScriptProblem> problems;

    private Script(List<Step> steps, List<ScriptProblem> problems) {
        this.steps = steps;
        this.problems = problems;
    }

    public List<Step> steps() {
        return steps;
    }

    public List<ScriptProblem> problems() {
        return problems;
    }

    public static Script parse(String source) {
        List<ScriptProblem> problems = new ArrayList<>();
        List<Step> root = new ArrayList<>();
        Deque<Open> open = new ArrayDeque<>();
        String[] lines = source.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            int space = line.indexOf(' ');
            String word = (space < 0 ? line : line.substring(0, space)).toLowerCase(Locale.ROOT);
            String rest = space < 0 ? "" : line.substring(space + 1).strip();
            int number = i + 1;
            Keyword keyword = Keyword.of(word);
            if (keyword == null) {
                problems.add(new ScriptProblem(number, "unknown command " + word));
                continue;
            }
            List<Step> current = open.isEmpty() ? root : open.peek().target();
            try {
                switch (keyword) {
                    case SAY -> add(current, rest.isEmpty() ? null : new Step.Say(rest), problems, number,
                            "say needs a message");
                    case COMMAND -> add(current, rest.isEmpty() ? null : new Step.Command(stripSlash(rest)), problems,
                            number, "command needs a command");
                    case ECHO -> add(current, rest.isEmpty() ? null : new Step.Echo(rest), problems, number,
                            "echo needs a message");
                    case TOAST -> add(current, rest.isEmpty() ? null : new Step.Toast(rest), problems, number,
                            "toast needs a message");
                    case COPY -> add(current, rest.isEmpty() ? null : new Step.Copy(rest), problems, number,
                            "copy needs some text");
                    case RUN -> add(current, rest.isEmpty() ? null : new Step.Run(rest), problems, number,
                            "run needs the name of a macro");
                    case SOUND -> add(current, sound(rest), problems, number,
                            "sound needs a name like bell or minecraft:block.anvil.land");
                    case WAIT -> wait(current, rest, problems, number);
                    case SET -> set(current, rest, problems, number);
                    case IF -> {
                        Open block = new Open(keyword, number);
                        block.test = test(rest, "if needs a test like health < 8", problems, number);
                        open.push(block);
                    }
                    case ELSE -> {
                        Open top = open.peek();
                        if (top == null || top.kind != Keyword.IF || top.inElse) {
                            problems.add(new ScriptProblem(number, "else without if"));
                        } else {
                            top.inElse = true;
                            top.otherwise = new ArrayList<>();
                        }
                    }
                    case REPEAT -> {
                        Open block = new Open(keyword, number);
                        int times = count(rest);
                        if (times < 1 || times > MAX_REPEAT) {
                            problems.add(new ScriptProblem(number, "repeat needs a number from 1 to " + MAX_REPEAT));
                            times = 1;
                        }
                        block.times = times;
                        open.push(block);
                    }
                    case FOR -> {
                        Open block = new Open(keyword, number);
                        Matcher matcher = FOR.matcher(rest);
                        if (matcher.matches()) {
                            block.name = matcher.group(1).toLowerCase(Locale.ROOT);
                            block.from = expr(matcher.group(2), problems, number);
                            block.to = expr(matcher.group(3), problems, number);
                            block.step = matcher.group(4) == null ? null : expr(matcher.group(4), problems, number);
                        } else {
                            problems.add(new ScriptProblem(number, "for needs a range like: for i from 1 to 10"));
                            block.name = "i";
                            block.from = Expr.FALSE;
                            block.to = Expr.FALSE;
                        }
                        open.push(block);
                    }
                    case WHILE -> {
                        Open block = new Open(keyword, number);
                        block.test = test(rest, "while needs a test like health < 20", problems, number);
                        open.push(block);
                    }
                    case BREAK, CONTINUE -> {
                        boolean inside = false;
                        for (Open block : open) {
                            inside |= block.loop();
                        }
                        if (!inside) {
                            problems.add(new ScriptProblem(number, keyword.word() + " only works inside a loop"));
                        } else {
                            current.add(keyword == Keyword.BREAK ? new Step.Break() : new Step.Continue());
                        }
                    }
                    case STOP -> current.add(new Step.Stop());
                    case END -> {
                        if (open.isEmpty()) {
                            problems.add(new ScriptProblem(number, "end without a block to close"));
                        } else {
                            Open done = open.pop();
                            (open.isEmpty() ? root : open.peek().target()).add(done.build());
                        }
                    }
                }
            } catch (ExprException exception) {
                problems.add(new ScriptProblem(number, exception.getMessage()));
            }
        }
        while (!open.isEmpty()) {
            Open done = open.pop();
            problems.add(new ScriptProblem(done.line, done.kind.word() + " is missing its end"));
            (open.isEmpty() ? root : open.peek().target()).add(done.build());
        }
        problems.sort((a, b) -> Integer.compare(a.line(), b.line()));
        return new Script(root, problems);
    }

    private static Expr test(String text, String missing, List<ScriptProblem> problems, int line) {
        if (text.isEmpty()) {
            problems.add(new ScriptProblem(line, missing));
            return Expr.FALSE;
        }
        return expr(text, problems, line);
    }

    private static Expr expr(String text, List<ScriptProblem> problems, int line) {
        try {
            return Expr.parse(text);
        } catch (ExprException exception) {
            problems.add(new ScriptProblem(line, exception.getMessage()));
            return Expr.FALSE;
        }
    }

    private static void add(List<Step> into, Step step, List<ScriptProblem> problems, int line, String problem) {
        if (step == null) {
            problems.add(new ScriptProblem(line, problem));
        } else {
            into.add(step);
        }
    }

    private static void set(List<Step> into, String rest, List<ScriptProblem> problems, int line) {
        Matcher matcher = SET.matcher(rest);
        if (!matcher.matches() || matcher.group(3).isEmpty()) {
            problems.add(new ScriptProblem(line, "set needs a name and a value like: set total 0"));
            return;
        }
        String name = matcher.group(1).toLowerCase(Locale.ROOT);
        String operator = matcher.group(2);
        String value = matcher.group(3);
        if (operator != null && operator.length() == 2) {
            value = name + " " + operator.charAt(0) + " (" + value + ")";
        }
        into.add(new Step.Set(name, expr(value, problems, line)));
    }

    private static void wait(List<Step> into, String rest, List<ScriptProblem> problems, int line) {
        Matcher until = WAIT_UNTIL.matcher(rest);
        if (until.matches()) {
            int timeout = 0;
            if (until.group(2) != null) {
                timeout = ticks(until.group(2));
                if (timeout < 0) {
                    problems.add(new ScriptProblem(line, "wait until needs a time after for, like 30s"));
                    timeout = 0;
                }
            }
            into.add(new Step.WaitUntil(expr(until.group(1), problems, line), timeout));
            return;
        }
        int ticks = ticks(rest);
        if (ticks >= 0) {
            into.add(new Step.Wait(ticks));
        } else if (rest.contains("{")) {
            into.add(new Step.WaitText(rest));
        } else {
            problems.add(new ScriptProblem(line, "wait needs a time like 20t, 2s or 1.5, or: wait until <test>"));
        }
    }

    private static Step sound(String text) {
        String[] parts = text.strip().split("\\s+");
        if (parts[0].isEmpty()) {
            return null;
        }
        try {
            float volume = parts.length > 1 ? Float.parseFloat(parts[1]) : 1f;
            float pitch = parts.length > 2 ? Float.parseFloat(parts[2]) : 1f;
            return new Step.Sound(parts[0], Math.max(0f, Math.min(4f, volume)), Math.max(0.5f, Math.min(2f, pitch)));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static String stripSlash(String text) {
        return text.startsWith("/") ? text.substring(1) : text;
    }

    private static int count(String text) {
        try {
            return Integer.parseInt(text.strip());
        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    public static int ticks(String text) {
        String value = text.strip().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) {
            return -1;
        }
        try {
            if (value.endsWith("t")) {
                return Math.max(0, Integer.parseInt(value.substring(0, value.length() - 1).strip()));
            }
            if (value.endsWith("s")) {
                value = value.substring(0, value.length() - 1).strip();
            }
            return Math.max(0, Math.round(Float.parseFloat(value) * 20f));
        } catch (NumberFormatException exception) {
            return -1;
        }
    }
}
