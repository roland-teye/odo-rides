package com.amalitech.odorides.tally;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record TallyResult(Map<String, Long> earningsByDriver, long poolFares,
        Set<String> poolNotes, Map<String, Path> tripFiles) {

    public TallyResult {
        earningsByDriver = Map.copyOf(earningsByDriver);
        poolNotes = Set.copyOf(poolNotes);
        tripFiles = Map.copyOf(tripFiles);
    }

    public long grandTotal() {
        long grandTotal = 0;
        for (long earnings : earningsByDriver.values()) {
            grandTotal += earnings;
        }
        return grandTotal;
    }

    public static TallyResult empty() {
        return new TallyResult(Map.of(), 0, Set.of(), Map.of());
    }

    public static TallyResult mergeAll(List<TallyResult> results) {
        Map<String, Long> earnings = new HashMap<>();
        Set<String> notes = new HashSet<>();
        Map<String, Path> trips = new HashMap<>();
        long poolFares = 0;
        for (TallyResult result : results) {
            requireNoSharedTrips(trips, result.tripFiles);
            result.earningsByDriver.forEach(
                    (driver, driverEarnings) -> earnings.merge(driver, driverEarnings, Long::sum));
            notes.addAll(result.poolNotes);
            trips.putAll(result.tripFiles);
            poolFares += result.poolFares;
        }
        return new TallyResult(earnings, poolFares, notes, trips);
    }

    private static void requireNoSharedTrips(Map<String, Path> trips, Map<String, Path> newTrips) {
        List<String> sharedTrips = newTrips.keySet().stream()
                .filter(trips::containsKey)
                .sorted()
                .toList();
        if (!sharedTrips.isEmpty()) {
            String firstTrip = sharedTrips.get(0);
            throw new DuplicateTripException("trip " + firstTrip + " is in both "
                    + trips.get(firstTrip) + " and " + newTrips.get(firstTrip)
                    + " (" + sharedTrips.size() + " repeated trips in all)");
        }
    }
}
