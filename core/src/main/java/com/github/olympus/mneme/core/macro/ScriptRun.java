package com.github.olympus.mneme.core.macro;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ScriptRun {
    public interface Actions {
        void say(String text);

        void command(String text);

        void echo(String text);

        void toast(String text);

        void sound(String name, float volume, float pitch);

        void copy(String text);

        void run(String name);

        default void error(String message) {
            echo("Macro stopped: " + message);
        }
    }

    public static final int MAX_LOOPS = 100000;

    private static final int STEPS_PER_TICK = 200;
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^{}]*)}");
    private static final Pattern PLAIN_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_.]*");

    private enum Loop {
        NONE,
        REPEAT,
        FOR,
        WHILE
    }

    private static final class Frame {
        final List<Step> steps;
        final Loop loop;
        int index;
        int left;
        String name;
        double current;
        double end;
        double step;
        Expr test;
        int rounds;
        boolean waited;

        Frame(List<Step> steps, Loop loop) {
            this.steps = steps;
            this.loop = loop;
        }
    }

    private final Deque<Frame> frames = new ArrayDeque<>();
    private final Map<String, Object> variables = new HashMap<>();
    private final Map<String, Object> inputs;
    private final Map<String, Expr> parsed = new HashMap<>();
    private int waiting;
    private Expr until;
    private int untilLeft = -1;
    private boolean yielded;

    public ScriptRun(Script script) {
        this(script, Map.of());
    }

    public ScriptRun(Script script, Map<String, Object> inputs) {
        this.inputs = inputs;
        frames.push(new Frame(script.steps(), Loop.NONE));
    }

    public boolean done() {
        return frames.isEmpty();
    }

    public void stop() {
        frames.clear();
    }

    public Object variable(String name) {
        return variables.get(name.toLowerCase(Locale.ROOT));
    }

    public void tick(Actions actions, Env game) {
        if (waiting > 0) {
            waiting--;
            return;
        }
        Env env = new Env() {
            @Override
            public Object lookup(String name) {
                Object value = variables.get(name);
                if (value == null) {
                    value = inputs.get(name);
                }
                return value != null ? value : game.lookup(name);
            }

            @Override
            public Object call(String name, List<Object> args) {
                return game.call(name, args);
            }
        };
        try {
            run(actions, env);
        } catch (ExprException exception) {
            frames.clear();
            actions.error(exception.getMessage());
        }
    }

    private void run(Actions actions, Env env) {
        if (until != null) {
            if (until.test(env)) {
                until = null;
            } else if (untilLeft > 0 && --untilLeft == 0) {
                until = null;
            } else {
                return;
            }
        }
        yielded = false;
        int budget = STEPS_PER_TICK;
        while (!frames.isEmpty() && waiting == 0 && until == null && !yielded && budget-- > 0) {
            Frame frame = frames.peek();
            if (frame.index >= frame.steps.size()) {
                finish(frame, env);
                continue;
            }
            execute(frame.steps.get(frame.index++), actions, env);
        }
    }

    private void execute(Step step, Actions actions, Env env) {
        if (step instanceof Step.Say say) {
            actions.say(expand(say.text(), env));
        } else if (step instanceof Step.Command command) {
            actions.command(expand(command.text(), env));
        } else if (step instanceof Step.Echo echo) {
            actions.echo(expand(echo.text(), env));
        } else if (step instanceof Step.Toast toast) {
            actions.toast(expand(toast.text(), env));
        } else if (step instanceof Step.Copy copy) {
            actions.copy(expand(copy.text(), env));
        } else if (step instanceof Step.Run run) {
            actions.run(expand(run.name(), env));
        } else if (step instanceof Step.Sound sound) {
            actions.sound(sound.name(), sound.volume(), sound.pitch());
        } else if (step instanceof Step.Wait wait) {
            pause(wait.ticks());
        } else if (step instanceof Step.WaitText text) {
            int ticks = Script.ticks(expand(text.text(), env));
            if (ticks < 0) {
                throw new ExprException("wait needs a time like 20t, 2s or 1.5");
            }
            pause(ticks);
        } else if (step instanceof Step.WaitUntil wait) {
            if (!wait.test().test(env)) {
                until = wait.test();
                untilLeft = wait.timeout() > 0 ? wait.timeout() : -1;
                markWaited();
            }
        } else if (step instanceof Step.Set set) {
            variables.put(set.name(), set.value().eval(env));
        } else if (step instanceof Step.If branch) {
            List<Step> chosen = branch.test().test(env) ? branch.then() : branch.otherwise();
            if (!chosen.isEmpty()) {
                frames.push(new Frame(chosen, Loop.NONE));
            }
        } else if (step instanceof Step.Repeat repeat) {
            Frame frame = new Frame(repeat.body(), Loop.REPEAT);
            frame.left = repeat.times();
            frames.push(frame);
        } else if (step instanceof Step.For loop) {
            startFor(loop, env);
        } else if (step instanceof Step.While loop) {
            if (loop.test().test(env)) {
                Frame frame = new Frame(loop.body(), Loop.WHILE);
                frame.test = loop.test();
                frames.push(frame);
            }
        } else if (step instanceof Step.Break) {
            leave(true);
        } else if (step instanceof Step.Continue) {
            leave(false);
        } else if (step instanceof Step.Stop) {
            frames.clear();
        }
    }

    private void startFor(Step.For loop, Env env) {
        double from = loop.from().number(env);
        double to = loop.to().number(env);
        double size = loop.step() == null ? 1 : Math.abs(loop.step().number(env));
        if (size == 0) {
            throw new ExprException("for cannot step by 0");
        }
        double step = to >= from ? size : -size;
        Frame frame = new Frame(loop.body(), Loop.FOR);
        frame.name = loop.name();
        frame.current = from;
        frame.end = to;
        frame.step = step;
        variables.put(frame.name, from);
        frames.push(frame);
    }

    private void finish(Frame frame, Env env) {
        switch (frame.loop) {
            case NONE -> frames.pop();
            case REPEAT -> {
                if (--frame.left > 0) {
                    again(frame);
                } else {
                    frames.pop();
                }
            }
            case FOR -> {
                double next = frame.current + frame.step;
                if (frame.step > 0 ? next <= frame.end : next >= frame.end) {
                    frame.current = next;
                    variables.put(frame.name, next);
                    again(frame);
                } else {
                    frames.pop();
                }
            }
            case WHILE -> {
                if (frame.test.test(env)) {
                    again(frame);
                    if (!frame.waited) {
                        yielded = true;
                    }
                    frame.waited = false;
                } else {
                    frames.pop();
                }
            }
        }
    }

    private void again(Frame frame) {
        if (++frame.rounds > MAX_LOOPS) {
            throw new ExprException("a loop ran more than " + MAX_LOOPS + " times");
        }
        frame.index = 0;
    }

    private void leave(boolean exit) {
        while (!frames.isEmpty() && frames.peek().loop == Loop.NONE) {
            frames.pop();
        }
        Frame frame = frames.peek();
        if (frame == null) {
            return;
        }
        if (exit) {
            frames.pop();
        } else {
            frame.index = frame.steps.size();
        }
    }

    private void pause(int ticks) {
        waiting = ticks;
        markWaited();
    }

    private void markWaited() {
        for (Frame frame : frames) {
            frame.waited = true;
        }
    }

    private String expand(String text, Env env) {
        if (text.indexOf('{') < 0) {
            return text;
        }
        Matcher matcher = PLACEHOLDER.matcher(text);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String inner = matcher.group(1).strip();
            Object value = null;
            if (inner.startsWith("=")) {
                String source = inner.substring(1).strip();
                Expr expr = parsed.get(source);
                if (expr == null) {
                    expr = Expr.parse(source);
                    parsed.put(source, expr);
                }
                value = expr.eval(env);
            } else if (PLAIN_NAME.matcher(inner).matches()) {
                value = env.lookup(inner.toLowerCase(Locale.ROOT));
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(value == null ? matcher.group() : Expr.format(value)));
        }
        matcher.appendTail(out);
        return out.toString();
    }
}
