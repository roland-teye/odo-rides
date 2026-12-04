package com.amalitech.odorides.trip;

public class TripParser {

    private static final String FIELD_SEPARATOR = ",";
    private static final int FIELD_COUNT = 4;
    private static final int DRIVER_FIELD = 0;
    private static final int TRIP_FIELD = 1;
    private static final int TYPE_FIELD = 2;
    private static final int FARE_FIELD = 3;

    public Trip parse(String line) {
        String[] fields = line.split(FIELD_SEPARATOR, -1);
        if (fields.length != FIELD_COUNT) {
            throw new MalformedRecordException(
                    "expected " + FIELD_COUNT + " fields but found " + fields.length);
        }
        TripType type = parseType(fields[TYPE_FIELD]);
        String driverId = fields[DRIVER_FIELD];
        String tripId = fields[TRIP_FIELD];
        long fare = parseFare(fields[FARE_FIELD]);
        return switch (type) {
            case STANDARD -> new StandardTrip(driverId, tripId, fare);
            case POOL -> new PoolTrip(driverId, tripId, fare);
        };
    }

    private TripType parseType(String text) {
        try {
            return TripType.valueOf(text);
        } catch (IllegalArgumentException e) {
            throw new MalformedRecordException("unknown trip type '" + text + "'", e);
        }
    }

    private long parseFare(String text) {
        long fare;
        try {
            fare = Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new MalformedRecordException("fare is not a whole number: '" + text + "'", e);
        }
        if (fare < 0) {
            throw new MalformedRecordException("fare is negative: '" + text + "'");
        }
        return fare;
    }
}