package com.amalitech.odorides.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.amalitech.odorides.trip.PoolTrip;
import com.amalitech.odorides.trip.StandardTrip;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TallyAccumulatorTest {

    private static final Path LOG_FILE = Path.of("trips_001_h06.log");

    private final TallyAccumulator accumulator = new TallyAccumulator(LOG_FILE);

    @Test
    void paysTheDriverEightyPercentOfAStandardFare() {
        accumulator.add(new StandardTrip("DRIVER_01", "T1", 1000));

        assertEquals(Map.of("DRIVER_01", 800L), accumulator.toResult().earningsByDriver());
    }

    @Test
    void paysTheDriverSeventyPercentOfAPoolFare() {
        accumulator.add(new PoolTrip("DRIVER_01", "T1", 1000));

        assertEquals(Map.of("DRIVER_01", 700L), accumulator.toResult().earningsByDriver());
    }

    @Test
    void roundsAStandardShareDownToTheWholePesewa() {
        accumulator.add(new StandardTrip("DRIVER_01", "T1", 1999));

        assertEquals(Map.of("DRIVER_01", 1599L), accumulator.toResult().earningsByDriver());
    }

    @Test
    void roundsAPoolShareDownToTheWholePesewa() {
        accumulator.add(new PoolTrip("DRIVER_01", "T1", 1999));

        assertEquals(Map.of("DRIVER_01", 1399L), accumulator.toResult().earningsByDriver());
    }

    @Test
    void roundsEachTripBeforeAddingItToTheDriversEarnings() {
        accumulator.add(new StandardTrip("DRIVER_01", "T1", 6));
        accumulator.add(new StandardTrip("DRIVER_01", "T2", 6));

        // 4 + 4 per trip; rounding the summed fare (12 * 80%) would give 9
        assertEquals(Map.of("DRIVER_01", 8L), accumulator.toResult().earningsByDriver());
    }

    @Test
    void addsUpEarningsForTheSameDriver() {
        accumulator.add(new StandardTrip("DRIVER_01", "T1", 1000));
        accumulator.add(new PoolTrip("DRIVER_01", "T2", 1000));

        assertEquals(Map.of("DRIVER_01", 1500L), accumulator.toResult().earningsByDriver());
    }

    @Test
    void keepsEachDriversEarningsSeparate() {
        accumulator.add(new StandardTrip("DRIVER_01", "T1", 1000));
        accumulator.add(new PoolTrip("DRIVER_02", "T2", 1000));

        assertEquals(Map.of("DRIVER_01", 800L, "DRIVER_02", 700L),
                accumulator.toResult().earningsByDriver());
    }

    @Test
    void addsTheFullFareOfAPoolTripToPoolFares() {
        accumulator.add(new PoolTrip("DRIVER_01", "T1", 1000));
        accumulator.add(new PoolTrip("DRIVER_02", "T2", 500));

        assertEquals(1500, accumulator.toResult().poolFares());
    }

    @Test
    void recordsASettlementNoteForAPoolTrip() {
        accumulator.add(new PoolTrip("DRIVER_02", "T9", 1000));

        assertEquals(Set.of("Pool trip T9 for DRIVER_02: fare 1000, driver share 70%"),
                accumulator.toResult().poolNotes());
    }

    @Test
    void leavesPoolFaresAndNotesAloneForAStandardTrip() {
        accumulator.add(new StandardTrip("DRIVER_01", "T1", 1000));

        TallyResult result = accumulator.toResult();
        assertEquals(0, result.poolFares());
        assertEquals(Set.of(), result.poolNotes());
    }

    @Test
    void givesAnEmptyResultWhenNoTripsWereAdded() {
        assertEquals(TallyResult.empty(), accumulator.toResult());
    }

    @Test
    void recordsTheFileEachTripCameFrom() {
        accumulator.add(new StandardTrip("DRIVER_01", "T1", 1000));
        accumulator.add(new PoolTrip("DRIVER_02", "T2", 1000));

        assertEquals(Map.of("T1", LOG_FILE, "T2", LOG_FILE), accumulator.toResult().tripFiles());
    }

    @Test
    void refusesATripThatAlreadyAppearedInTheFile() {
        accumulator.add(new StandardTrip("DRIVER_01", "T1", 1000));

        DuplicateTripException failure = assertThrows(DuplicateTripException.class,
                () -> accumulator.add(new StandardTrip("DRIVER_01", "T1", 1000)));

        assertEquals("trip T1 already appeared earlier in this file", failure.getMessage());
    }

    @Test
    void doesNotPayARefusedTrip() {
        accumulator.add(new PoolTrip("DRIVER_01", "T1", 1000));

        assertThrows(DuplicateTripException.class,
                () -> accumulator.add(new PoolTrip("DRIVER_01", "T1", 1000)));

        TallyResult result = accumulator.toResult();
        assertEquals(Map.of("DRIVER_01", 700L), result.earningsByDriver());
        assertEquals(1000, result.poolFares());
    }
}
