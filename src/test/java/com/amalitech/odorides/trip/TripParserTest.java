package com.amalitech.odorides.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

class TripParserTest {

    private final TripParser parser = new TripParser();

    @Test
    void parsesAStandardTrip() {
        Trip trip = parser.parse("DRIVER_01,T001-01,STANDARD,2500");

        assertEquals(new StandardTrip("DRIVER_01", "T001-01", 2500), trip);
    }

    @Test
    void parsesAPoolTrip() {
        Trip trip = parser.parse("DRIVER_02,T001-02,POOL,4000");

        assertEquals(new PoolTrip("DRIVER_02", "T001-02", 4000), trip);
    }

    @Test
    void rejectsAnUnknownTripType() {
        assertRejected("DRIVER_01,T-1,UNKNOWN,5000", "unknown trip type 'UNKNOWN'");
    }

    @Test
    void treatsTripTypesAsCaseSensitive() {
        assertRejected("DRIVER_01,T-1,standard,100", "unknown trip type 'standard'");
    }

    @Test
    void rejectsARecordWithTooFewFields() {
        assertRejected("DRIVER_01,T-1,STANDARD", "expected 4 fields but found 3");
    }

    @Test
    void rejectsARecordWithTooManyFields() {
        assertRejected("DRIVER_01,T-1,STANDARD,100,extra", "expected 4 fields but found 5");
    }

    @Test
    void rejectsABlankLine() {
        assertRejected("", "expected 4 fields but found 1");
    }

    @Test
    void rejectsAFareThatIsNotANumber() {
        assertRejected("DRIVER_01,T-1,STANDARD,abc", "fare is not a whole number: 'abc'");
    }

    @Test
    void rejectsAnEmptyFare() {
        assertRejected("DRIVER_01,T-1,STANDARD,", "fare is not a whole number: ''");
    }

    @Test
    void acceptsAZeroFare() {
        assertEquals(new StandardTrip("DRIVER_01", "T-1", 0),
                parser.parse("DRIVER_01,T-1,STANDARD,0"));
    }

    @Test
    void rejectsANegativeFare() {
        assertRejected("DRIVER_01,T-1,STANDARD,-500", "fare is negative: '-500'");
    }

    @Test
    void checksTheTripTypeBeforeTheFare() {
        assertRejected("DRIVER_01,T-1,UNKNOWN,abc", "unknown trip type 'UNKNOWN'");
    }

    @Test
    void keepsTheOriginalCauseOfABadFare() {
        MalformedRecordException failure = assertThrows(MalformedRecordException.class,
                () -> parser.parse("DRIVER_01,T-1,STANDARD,abc"));

        assertInstanceOf(NumberFormatException.class, failure.getCause());
    }

    private void assertRejected(String line, String expectedMessage) {
        MalformedRecordException failure =
                assertThrows(MalformedRecordException.class, () -> parser.parse(line));

        assertEquals(expectedMessage, failure.getMessage());
    }
}