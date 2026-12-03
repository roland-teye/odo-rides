package com.amalitech.odorides.tally;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.amalitech.odorides.trip.Trip;
import com.amalitech.odorides.trip.PoolTrip;
import com.amalitech.odorides.trip.StandardTrip;

/**
 * Applies the settlement rules to trips, one at a time, and builds the {@link TallyResult}.
 * Not thread-safe: create one per task and keep it on that task's thread.
 */
public class TallyAccumulator {

    private static final int STANDARD_DRIVER_PERCENT = 80;
    private static final int POOL_DRIVER_PERCENT = 70;

    private final Map<String, Long> earningsByDriver = new HashMap<>();
    private final Set<String> poolNotes = new HashSet<>();
    private long poolFares;

    public void add(Trip trip) {
        switch (trip) {
            case StandardTrip standard -> addEarnings(standard, STANDARD_DRIVER_PERCENT);
            case PoolTrip pool -> addPoolTrip(pool);
        }
    }

    public TallyResult toResult() {
        return new TallyResult(earningsByDriver, poolFares, poolNotes);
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