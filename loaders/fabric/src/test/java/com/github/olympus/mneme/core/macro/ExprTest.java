package com.github.olympus.mneme.core.macro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ExprTest {
    private static final Map<String, Object> VALUES = Map.of(
            "health", 12.0,
            "item", "diamond",
            "message", "Hello World",
            "raining", true,
            "n", 3.0);

    private static final Env ENV = new Env() {
        @Override
        public Object lookup(String name) {
            return VALUES.get(name);
        }

        @Override
        public Object call(String name, List<Object> args) {
            return name.equals("count") ? 7.0 : null;
        }
    };

    private static Object eval(String source) {
        return Expr.parse(source).eval(ENV);
    }

    private static boolean test(String source) {
        return Expr.parse(source).test(ENV);
    }

    @Test
    void doesArithmeticWithPrecedence() {
        assertEquals(14.0, eval("2 + 3 * 4"));
        assertEquals(20.0, eval("(2 + 3) * 4"));
        assertEquals(1.0, eval("10 % 3"));
        assertEquals(-5.0, eval("-5"));
        assertEquals(2.5, eval("5 / 2"));
    }

    @Test
    void comparesNumbersAndWords() {
        assertTrue(test("health < 20"));
        assertFalse(test("health >= 13"));
        assertTrue(test("health == 12"));
        assertTrue(test("health = 12"));
        assertTrue(test("item == diamond"));
        assertTrue(test("item == DIAMOND"));
        assertTrue(test("item != stone"));
        assertTrue(test("\"10\" > 9"));
    }

    @Test
    void combinesTestsWithWordsOrSymbols() {
        assertTrue(test("health < 20 and raining"));
        assertTrue(test("health > 20 or raining"));
        assertTrue(test("not (health > 20)"));
        assertTrue(test("!(health > 20) && true"));
        assertFalse(test("health > 20 and raining"));
    }

    @Test
    void containsIsCaseBlind() {
        assertTrue(test("message contains hello"));
        assertFalse(test("message contains bye"));
        assertTrue(test("contains(message, \"WORLD\")"));
    }

    @Test
    void plusJoinsTextAndAddsNumbers() {
        assertEquals("diamond 3", eval("item + \" \" + n"));
        assertEquals(15.0, eval("health + n"));
    }

    @Test
    void unknownWordsAreTheirOwnText() {
        assertEquals("nothing", eval("nothing"));
        assertTrue(test("nothing == nothing"));
    }

    @Test
    void bracesWorkAsNames() {
        assertTrue(test("{health} < 20"));
    }

    @Test
    void callsBuiltInAndGameFunctions() {
        assertEquals(5.0, eval("max(2, 5, 3)"));
        assertEquals(2.0, eval("min(2, 5, 3)"));
        assertEquals(4.0, eval("abs(-4)"));
        assertEquals(3.0, eval("round(2.6)"));
        assertEquals(5.0, eval("len(\"hello\")"));
        assertEquals("ABC", eval("upper(\"abc\")"));
        assertEquals(7.0, eval("count(diamond)"));
        double dice = (double) eval("random(1, 6)");
        assertTrue(dice >= 1 && dice <= 6);
    }

    @Test
    void formatsWholeNumbersWithoutDecimals() {
        assertEquals("3", Expr.format(3.0));
        assertEquals("2.5", Expr.format(2.5));
        assertEquals("0.3333", Expr.format(1.0 / 3));
        assertEquals("true", Expr.format(true));
    }

    @Test
    void truthinessFollowsWhatPeopleExpect() {
        assertTrue(Expr.truthy(1.0));
        assertFalse(Expr.truthy(0.0));
        assertFalse(Expr.truthy(""));
        assertFalse(Expr.truthy("false"));
        assertTrue(Expr.truthy("yes"));
    }

    @Test
    void rejectsBrokenTests() {
        assertThrows(ExprException.class, () -> Expr.parse("health <"));
        assertThrows(ExprException.class, () -> Expr.parse("(1 + 2"));
        assertThrows(ExprException.class, () -> Expr.parse("1 +* 2"));
        assertThrows(ExprException.class, () -> Expr.parse("\"open"));
        assertThrows(ExprException.class, () -> Expr.parse(""));
    }

    @Test
    void reportsRuntimeMistakes() {
        assertThrows(ExprException.class, () -> eval("1 / 0"));
        assertThrows(ExprException.class, () -> eval("item * 2"));
        assertThrows(ExprException.class, () -> eval("nope(1)"));
    }
}
