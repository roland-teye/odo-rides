package com.amalitech.odorides.trip;

public sealed interface Trip permits StandardTrip, PoolTrip {

    String driverId();

    String tripId();

    long fare();
}