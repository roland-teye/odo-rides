package com.amalitech.odorides.trip;

public record StandardTrip(String driverId, String tripId, long fare) implements Trip {
}