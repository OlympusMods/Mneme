package com.github.olympus.mneme.core.macro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ScriptTest {
    private static List<String> problems(String source) {
        return Script.parse(source).problems().stream().map(p -> p.line() + ": " + p.message()).toList();
    }

    @Test
    void parsesPlainCommands() {
        Script script = Script.parse("say hi\ncmd /time set day\n# note\n\nwait 2s\nsound bell 2 1.5");
        assertTrue(script.problems().isEmpty());
        assertEquals(new Step.Say("hi"), script.steps().get(0));
        assertEquals(new Step.Command("time set day"), script.steps().get(1));
        assertEquals(new Step.Wait(40), script.steps().get(2));
        assertEquals(new Step.Sound("bell", 2f, 1.5f), script.steps().get(3));
    }

    @Test
    void parsesNestedBlocks() {
        Script script = Script.parse("""
                repeat 2
                  if health < 5
                    say low
                  else
                    say fine
                  end
                end
                """);
        assertTrue(script.problems().isEmpty());
        Step.Repeat repeat = assertInstanceOf(Step.Repeat.class, script.steps().get(0));
        Step.If branch = assertInstanceOf(Step.If.class, repeat.body().get(0));
        assertEquals(List.of(new Step.Say("low")), branch.then());
        assertEquals(List.of(new Step.Say("fine")), branch.otherwise());
    }

    @Test
    void parsesForWithAndWithoutStep() {
        Script script = Script.parse("for i from 1 to 3\nsay {i}\nend\nfor j from 10 to 0 step 5\nend");
        assertTrue(script.problems().isEmpty());
        Step.For plain = assertInstanceOf(Step.For.class, script.steps().get(0));
        assertEquals("i", plain.name());
        assertEquals(null, plain.step());
        Step.For stepped = assertInstanceOf(Step.For.class, script.steps().get(1));
        assertTrue(stepped.step() != null);
    }

    @Test
    void parsesWaitUntilWithATimeout() {
        Script script = Script.parse("wait until health > 3 for 5s\nwait until raining");
        assertTrue(script.problems().isEmpty());
        assertEquals(100, assertInstanceOf(Step.WaitUntil.class, script.steps().get(0)).timeout());
        assertEquals(0, assertInstanceOf(Step.WaitUntil.class, script.steps().get(1)).timeout());
    }

    @Test
    void parsesCompoundSet() {
        Script script = Script.parse("set n += 2\nset total = 4\nset best max(best, 3)");
        assertTrue(script.problems().isEmpty());
        assertEquals(3, script.steps().size());
    }

    @Test
    void keepsTheTimeOfAWaitWithAPlaceholder() {
        Script script = Script.parse("wait {=n * 2}s");
        assertTrue(script.problems().isEmpty());
        assertInstanceOf(Step.WaitText.class, script.steps().get(0));
    }

    @Test
    void reportsProblemsWithLineNumbers() {
        assertEquals(List.of("2: unknown command flarp"), problems("say hi\nflarp now"));
        assertEquals(List.of("1: end without a block to close"), problems("end"));
        assertEquals(List.of("1: else without if"), problems("else"));
        assertEquals(List.of("2: if is missing its end"), problems("say hi\nif health < 3\nsay low"));
        assertEquals(List.of("1: break only works inside a loop"), problems("break"));
        assertEquals(List.of("1: say needs a message"), problems("say"));
        assertEquals(List.of("1: repeat needs a number from 1 to 1000"), problems("repeat 0\nend"));
    }

    @Test
    void reportsBrokenTestsButKeepsTheBlockStructure() {
        List<String> found = problems("if health <\nsay hi\nend\nsay done");
        assertEquals(1, found.size());
        assertTrue(found.get(0).startsWith("1: "));
    }

    @Test
    void reportsBadForAndSet() {
        assertTrue(problems("for i 1 3\nend").get(0).startsWith("1: for needs a range"));
        assertTrue(problems("set").get(0).startsWith("1: set needs a name"));
        assertTrue(problems("set total").get(0).startsWith("1: set needs a name"));
    }

    @Test
    void breakAndContinueWorkInsideAnIfInsideALoop() {
        assertTrue(problems("while true\nif true\nbreak\nend\ncontinue\nend").isEmpty());
    }

    @Test
    void parsesTimesLikeTheEditorSaysTheyWork() {
        assertEquals(20, Script.ticks("20t"));
        assertEquals(40, Script.ticks("2s"));
        assertEquals(30, Script.ticks("1.5"));
        assertEquals(-1, Script.ticks("soon"));
    }
}
