package com.amalitech.odorides;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ArgumentsTest {

    private static final int RUNS_POSITION = 1;
    private static final int DEFAULT_RUNS = 200;

    @Test
    void readsTheCommandFromTheFirstArgument() {
        assertEquals("stress", arguments("stress", "5").commandOr("run"));
    }

    @Test
    void usesTheDefaultCommandWhenThereAreNoArguments() {
        assertEquals("run", arguments().commandOr("run"));
    }

    @Test
    void readsAPositiveNumber() {
        assertEquals(500, runsFrom(arguments("stress", "500")));
    }

    @Test
    void acceptsTheLargestNineDigitNumber() {
        assertEquals(999999999, runsFrom(arguments("stress", "999999999")));
    }

    @Test
    void usesTheDefaultWhenTheNumberIsLeftOut() {
        assertEquals(DEFAULT_RUNS, runsFrom(arguments("stress")));
    }

    @Test
    void rejectsZero() {
        assertRejected("0");
    }

    @Test
    void rejectsANegativeNumber() {
        assertRejected("-3");
    }

    @Test
    void rejectsSomethingThatIsNotANumber() {
        assertRejected("abc");
    }

    @Test
    void rejectsANumberTooLargeForAnInt() {
        assertRejected("9999999999");
    }

    @Test
    void namesTheArgumentAndTheValueItRejected() {
        Arguments arguments = arguments("stress", "abc");

        IllegalArgumentException failure =
                assertThrows(IllegalArgumentException.class, () -> runsFrom(arguments));

        assertEquals("runs must be a whole number from 1 to 999999999, not \"abc\"",
                failure.getMessage());
    }

    private static void assertRejected(String value) {
        Arguments arguments = arguments("stress", value);

        assertThrows(IllegalArgumentException.class, () -> runsFrom(arguments));
    }

    private static int runsFrom(Arguments arguments) {
        return arguments.positiveIntOr(RUNS_POSITION, "runs", DEFAULT_RUNS);
    }

    private static Arguments arguments(String... values) {
        return new Arguments(values);
    }
}
