package com.amalitech.odorides.tally;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public record TallyResult(
        Map<String, Long> earningsByDriver, long poolFares, Set<String> poolNotes) {

    public TallyResult {
        earningsByDriver = Map.copyOf(earningsByDriver);
        poolNotes = Set.copyOf(poolNotes);
    }

    public long grandTotal() {
        long grandTotal = 0;
        for (long earnings : earningsByDriver.values()) {
            grandTotal += earnings;
        }
        return grandTotal;
    }

    public static TallyResult empty() {
        return new TallyResult(Map.of(), 0, Set.of());
    }

    public TallyResult merge(TallyResult otherResult) {
        Map<String, Long> mergedEarnings = new HashMap<>(earningsByDriver);
        otherResult.earningsByDriver.forEach(
                (driver, earnings) -> mergedEarnings.merge(driver, earnings, Long::sum));
        Set<String> mergedNotes = new HashSet<>(poolNotes);
        mergedNotes.addAll(otherResult.poolNotes);
        return new TallyResult(mergedEarnings, poolFares + otherResult.poolFares, mergedNotes);
    }
}