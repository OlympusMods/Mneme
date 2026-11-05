package com.github.olympus.mneme.core.macro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ScriptRunTest {
    private final List<String> said = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();
    private final List<String> ran = new ArrayList<>();
    private final Map<String, Object> game = new HashMap<>();

    private final ScriptRun.Actions actions = new ScriptRun.Actions() {
        @Override
        public void say(String text) {
            said.add(text);
        }

        @Override
        public void command(String text) {
            said.add("/" + text);
        }

        @Override
        public void echo(String text) {
            said.add("echo " + text);
        }

        @Override
        public void toast(String text) {
            said.add("toast " + text);
        }

        @Override
        public void sound(String name, float volume, float pitch) {
            said.add("sound " + name);
        }

        @Override
        public void copy(String text) {
            said.add("copy " + text);
        }

        @Override
        public void run(String name) {
            ran.add(name);
        }

        @Override
        public void error(String message) {
            errors.add(message);
        }
    };

    private final Env env = name -> game.get(name);

    private ScriptRun start(String source) {
        Script script = Script.parse(source);
        assertTrue(script.problems().isEmpty(), script.problems().toString());
        return new ScriptRun(script);
    }

    private int finish(ScriptRun run, int limit) {
        int ticks = 0;
        while (!run.done() && ticks < limit) {
            run.tick(actions, env);
            ticks++;
        }
        return ticks;
    }

    @Test
    void runsStepsInOrderAndWaits() {
        ScriptRun run = start("say a\nwait 2t\nsay b");
        run.tick(actions, env);
        assertEquals(List.of("a"), said);
        finish(run, 10);
        assertEquals(List.of("a", "b"), said);
    }

    @Test
    void forLoopsCountUpAndDown() {
        finish(start("for i from 1 to 4\nsay {i}\nend"), 10);
        assertEquals(List.of("1", "2", "3", "4"), said);
        said.clear();
        finish(start("for i from 6 to 0 step 3\nsay {i}\nend"), 10);
        assertEquals(List.of("6", "3", "0"), said);
    }

    @Test
    void forLoopWithEqualEndsRunsOnce() {
        finish(start("for i from 3 to 3\nsay {i}\nend\nsay after"), 10);
        assertEquals(List.of("3", "after"), said);
    }

    @Test
    void forLoopCountsDownByItselfAndStepIsASize() {
        finish(start("for i from 5 to 1\nsay {i}\nend"), 10);
        assertEquals(List.of("5", "4", "3", "2", "1"), said);
        said.clear();
        finish(start("for i from 0 to 6 step -3\nsay {i}\nend"), 10);
        assertEquals(List.of("0", "3", "6"), said);
    }

    @Test
    void forLoopCannotStepByZero() {
        finish(start("for i from 1 to 3 step 0\nend"), 10);
        assertEquals(1, errors.size());
    }

    @Test
    void whileLoopsUseVariables() {
        finish(start("set n 0\nwhile n < 3\nset n n + 1\nsay {n}\nend\nsay done"), 50);
        assertEquals(List.of("1", "2", "3", "done"), said);
    }

    @Test
    void whileLoopThatNeverWaitsYieldsEveryTick() {
        ScriptRun run = start("set n 0\nwhile true\nset n n + 1\nend");
        for (int i = 0; i < 5; i++) {
            run.tick(actions, env);
        }
        assertFalse(run.done());
        assertEquals(5.0, (double) run.variable("n"), 1.0);
        run.stop();
        assertTrue(run.done());
    }

    @Test
    void whileLoopStopsWhenItRunsAway() {
        ScriptRun run = start("while true\nend");
        finish(run, ScriptRun.MAX_LOOPS + 50);
        assertEquals(1, errors.size());
        assertTrue(run.done());
    }

    @Test
    void ifPicksABranch() {
        game.put("health", 4.0);
        finish(start("if health < 8\nsay low\nelse\nsay fine\nend"), 10);
        assertEquals(List.of("low"), said);
        said.clear();
        game.put("health", 15.0);
        finish(start("if health < 8\nsay low\nelse\nsay fine\nend"), 10);
        assertEquals(List.of("fine"), said);
    }

    @Test
    void breakLeavesTheLoopAndContinueSkipsToTheNextRound() {
        finish(start("for i from 1 to 6\nif i == 2\ncontinue\nend\nif i == 5\nbreak\nend\nsay {i}\nend\nsay out"), 20);
        assertEquals(List.of("1", "3", "4", "out"), said);
    }

    @Test
    void stopEndsTheScript() {
        finish(start("say a\nstop\nsay b"), 5);
        assertEquals(List.of("a"), said);
    }

    @Test
    void waitUntilBlocksUntilTheTestPasses() {
        ScriptRun run = start("say start\nwait until ready\nsay go");
        game.put("ready", false);
        for (int i = 0; i < 5; i++) {
            run.tick(actions, env);
        }
        assertEquals(List.of("start"), said);
        game.put("ready", true);
        run.tick(actions, env);
        assertEquals(List.of("start", "go"), said);
    }

    @Test
    void waitUntilGivesUpAfterItsTimeout() {
        ScriptRun run = start("wait until ready for 3t\nsay late");
        game.put("ready", false);
        finish(run, 10);
        assertEquals(List.of("late"), said);
    }

    @Test
    void placeholdersReadVariablesInputsAndGameValues() {
        game.put("x", 10.0);
        Script script = Script.parse("set total 2\nsay {total} at {x} got {item} {unknown} {=total * 3}");
        ScriptRun run = new ScriptRun(script, Map.of("item", "dirt"));
        finish(run, 5);
        assertEquals(List.of("2 at 10 got dirt {unknown} 6"), said);
    }

    @Test
    void bracesInCommandsStayUntouched() {
        finish(start("command tellraw @a {\"text\":\"hi\"}"), 5);
        assertEquals(List.of("/tellraw @a {\"text\":\"hi\"}"), said);
    }

    @Test
    void waitTextUsesTheValueAtRunTime() {
        ScriptRun run = start("set n 1\nwait {=n * 2}t\nsay done");
        run.tick(actions, env);
        assertTrue(said.isEmpty());
        finish(run, 10);
        assertEquals(List.of("done"), said);
    }

    @Test
    void runAndCopyAreHandedToTheGame() {
        finish(start("run Morning\ncopy x is {x}"), 5);
        assertEquals(List.of("Morning"), ran);
        assertEquals(List.of("copy x is {x}"), said);
    }

    @Test
    void runtimeErrorsStopTheScriptAndAreReported() {
        finish(start("say a\nset n 1 / 0\nsay b"), 5);
        assertEquals(List.of("a"), said);
        assertEquals(1, errors.size());
    }

    @Test
    void repeatStillRunsEverythingInOneTick() {
        ScriptRun run = start("repeat 3\nsay hi\nend");
        run.tick(actions, env);
        assertEquals(3, said.size());
        assertTrue(run.done());
    }
}
