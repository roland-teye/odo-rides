package com.amalitech.odorides.trip;

public record PoolTrip(String driverId, String tripId, long fare) implements Trip {
}