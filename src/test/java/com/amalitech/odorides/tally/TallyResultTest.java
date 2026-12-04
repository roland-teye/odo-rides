package com.amalitech.odorides.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TallyResultTest {

    private static final Path FILE_A = Path.of("trips_001_h06.log");
    private static final Path FILE_B = Path.of("trips_002_h07.log");
    private static final Path FILE_C = Path.of("trips_003_h08.log");

    private final TallyResult first = new TallyResult(Map.of("DRIVER_01", 800L, "DRIVER_02", 700L),
            1000, Set.of("note A"), Map.of("T1", FILE_A, "T2", FILE_A));
    private final TallyResult second = new TallyResult(Map.of("DRIVER_02", 300L, "DRIVER_03", 50L),
            400, Set.of("note B"), Map.of("T3", FILE_B));
    private final TallyResult third =
            new TallyResult(Map.of("DRIVER_01", 5L), 70, Set.of("note C"), Map.of("T4", FILE_C));

    @Test
    void grandTotalAddsUpEveryDriversEarnings() {
        assertEquals(1500, first.grandTotal());
    }

    @Test
    void emptyHasNoEarningsNoPoolFaresAndNoNotes() {
        TallyResult empty = TallyResult.empty();

        assertEquals(Map.of(), empty.earningsByDriver());
        assertEquals(0, empty.poolFares());
        assertEquals(Set.of(), empty.poolNotes());
        assertEquals(Map.of(), empty.tripFiles());
    }

    @Test
    void mergingNothingGivesAnEmptyResult() {
        assertEquals(TallyResult.empty(), TallyResult.mergeAll(List.of()));
    }

    @Test
    void mergingWithEmptyChangesNothing() {
        assertEquals(first, merged(first, TallyResult.empty()));
        assertEquals(first, merged(TallyResult.empty(), first));
    }

    @Test
    void mergeAddsEarningsOfTheSameDriverAndKeepsTheOthers() {
        assertEquals(Map.of("DRIVER_01", 800L, "DRIVER_02", 1000L, "DRIVER_03", 50L),
                merged(first, second).earningsByDriver());
    }

    @Test
    void mergeAddsPoolFares() {
        assertEquals(1400, merged(first, second).poolFares());
    }

    @Test
    void mergeCombinesPoolNotes() {
        assertEquals(Set.of("note A", "note B"), merged(first, second).poolNotes());
    }

    @Test
    void mergeKeepsTheFileOfEveryTrip() {
        assertEquals(Map.of("T1", FILE_A, "T2", FILE_A, "T3", FILE_B),
                merged(first, second).tripFiles());
    }

    @Test
    void mergeRefusesATripThatIsInBothResults() {
        TallyResult resent = new TallyResult(Map.of("DRIVER_01", 800L), 0, Set.of(),
                Map.of("T2", FILE_B, "T1", FILE_B));

        DuplicateTripException failure =
                assertThrows(DuplicateTripException.class, () -> merged(first, resent));

        assertEquals("trip T1 is in both trips_001_h06.log and trips_002_h07.log"
                + " (2 repeated trips in all)", failure.getMessage());
    }

    @Test
    void mergeGivesTheSameResultInEitherOrder() {
        assertEquals(merged(first, second), merged(second, first));
    }

    @Test
    void mergeGivesTheSameResultHoweverItIsGrouped() {
        assertEquals(merged(merged(first, second), third), merged(first, merged(second, third)));
    }

    @Test
    void mergeLeavesBothInputsUnchanged() {
        merged(first, second);

        assertEquals(Map.of("DRIVER_01", 800L, "DRIVER_02", 700L), first.earningsByDriver());
        assertEquals(Map.of("DRIVER_02", 300L, "DRIVER_03", 50L), second.earningsByDriver());
    }

    @Test
    void earningsCannotBeChangedThroughTheResult() {
        assertThrows(UnsupportedOperationException.class,
                () -> first.earningsByDriver().put("DRIVER_09", 1L));
    }

    @Test
    void tripFilesCannotBeChangedThroughTheResult() {
        assertThrows(UnsupportedOperationException.class,
                () -> first.tripFiles().put("T9", FILE_C));
    }

    @Test
    void poolNotesCannotBeChangedThroughTheResult() {
        assertThrows(UnsupportedOperationException.class, () -> first.poolNotes().add("note Z"));
    }

    @Test
    void laterChangesToTheCallersCollectionsDoNotReachTheResult() {
        Map<String, Long> earnings = new HashMap<>(Map.of("DRIVER_01", 800L));
        Set<String> notes = new HashSet<>(Set.of("note A"));
        TallyResult result = new TallyResult(earnings, 0, notes, Map.of());

        earnings.put("DRIVER_01", 1L);
        notes.add("note B");

        assertEquals(Map.of("DRIVER_01", 800L), result.earningsByDriver());
        assertEquals(Set.of("note A"), result.poolNotes());
    }

    private static TallyResult merged(TallyResult... results) {
        return TallyResult.mergeAll(List.of(results));
    }
}
