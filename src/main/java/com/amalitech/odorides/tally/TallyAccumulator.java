package com.amalitech.odorides.tally;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.amalitech.odorides.trip.Trip;
import com.amalitech.odorides.trip.PoolTrip;
import com.amalitech.odorides.trip.StandardTrip;

/**
 * Applies the settlement rules to trips, one at a time, and builds the {@link TallyResult}.
 * Each trip ID may appear only once. Not thread-safe: create one per file and keep it on
 * that task's thread.
 */
public class TallyAccumulator {

    private static final int STANDARD_DRIVER_PERCENT = 80;
    private static final int POOL_DRIVER_PERCENT = 70;

    private final Path logFile;
    private final Map<String, Long> earningsByDriver = new HashMap<>();
    private final Set<String> poolNotes = new HashSet<>();
    private final Map<String, Path> tripFiles = new HashMap<>();
    private long poolFares;

    public TallyAccumulator(Path logFile) {
        this.logFile = logFile;
    }

    /**
     * Applies the settlement rules to one trip.
     *
     * @throws DuplicateTripException if a trip with the same ID was already added
     */
    public void add(Trip trip) {
        recordTrip(trip);
        switch (trip) {
            case StandardTrip standard -> addEarnings(standard, STANDARD_DRIVER_PERCENT);
            case PoolTrip pool -> addPoolTrip(pool);
        }
    }

    public TallyResult toResult() {
        return new TallyResult(earningsByDriver, poolFares, poolNotes, tripFiles);
    }

    private void recordTrip(Trip trip) {
        if (tripFiles.putIfAbsent(trip.tripId(), logFile) != null) {
            throw new DuplicateTripException(
                    "trip " + trip.tripId() + " already appeared earlier in this file");
        }
    }

    private void addPoolTrip(PoolTrip pool) {
        addEarnings(pool, POOL_DRIVER_PERCENT);
        poolFares += pool.fare();
        poolNotes.add("Pool trip " + pool.tripId() + " for " + pool.driverId()
                + ": fare " + pool.fare() + ", driver share " + POOL_DRIVER_PERCENT + "%");
    }

    private void addEarnings(Trip trip, int driverPercent) {
        earningsByDriver.merge(trip.driverId(), trip.fare() * driverPercent / 100, Long::sum);
    }
}