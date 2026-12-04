package com.amalitech.odorides.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TallyResultTest {

    private final TallyResult first =
            new TallyResult(Map.of("DRIVER_01", 800L, "DRIVER_02", 700L), 1000, Set.of("note A"));
    private final TallyResult second =
            new TallyResult(Map.of("DRIVER_02", 300L, "DRIVER_03", 50L), 400, Set.of("note B"));
    private final TallyResult third =
            new TallyResult(Map.of("DRIVER_01", 5L), 70, Set.of("note C"));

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
    }

    @Test
    void mergingWithEmptyChangesNothing() {
        assertEquals(first, first.merge(TallyResult.empty()));
        assertEquals(first, TallyResult.empty().merge(first));
    }

    @Test
    void mergeAddsEarningsOfTheSameDriverAndKeepsTheOthers() {
        assertEquals(Map.of("DRIVER_01", 800L, "DRIVER_02", 1000L, "DRIVER_03", 50L),
                first.merge(second).earningsByDriver());
    }

    @Test
    void mergeAddsPoolFares() {
        assertEquals(1400, first.merge(second).poolFares());
    }

    @Test
    void mergeCombinesPoolNotes() {
        assertEquals(Set.of("note A", "note B"), first.merge(second).poolNotes());
    }

    @Test
    void mergeGivesTheSameResultInEitherOrder() {
        assertEquals(first.merge(second), second.merge(first));
    }

    @Test
    void mergeGivesTheSameResultHoweverItIsGrouped() {
        assertEquals(first.merge(second).merge(third), first.merge(second.merge(third)));
    }

    @Test
    void mergeLeavesBothInputsUnchanged() {
        first.merge(second);

        assertEquals(Map.of("DRIVER_01", 800L, "DRIVER_02", 700L), first.earningsByDriver());
        assertEquals(Map.of("DRIVER_02", 300L, "DRIVER_03", 50L), second.earningsByDriver());
    }

    @Test
    void earningsCannotBeChangedThroughTheResult() {
        assertThrows(UnsupportedOperationException.class,
                () -> first.earningsByDriver().put("DRIVER_09", 1L));
    }

    @Test
    void poolNotesCannotBeChangedThroughTheResult() {
        assertThrows(UnsupportedOperationException.class, () -> first.poolNotes().add("note Z"));
    }

    @Test
    void laterChangesToTheCallersCollectionsDoNotReachTheResult() {
        Map<String, Long> earnings = new HashMap<>(Map.of("DRIVER_01", 800L));
        Set<String> notes = new HashSet<>(Set.of("note A"));
        TallyResult result = new TallyResult(earnings, 0, notes);

        earnings.put("DRIVER_01", 1L);
        notes.add("note B");

        assertEquals(Map.of("DRIVER_01", 800L), result.earningsByDriver());
        assertEquals(Set.of("note A"), result.poolNotes());
    }
}
