package com.amalitech.odorides.trip;

public class TripParser {

    private static final String FIELD_SEPARATOR = ",";
    private static final int FIELD_COUNT = 4;

    public Trip parse(String line) {
        String[] fields = line.split(FIELD_SEPARATOR, -1);
        if (fields.length != FIELD_COUNT) {
            throw new MalformedRecordException(
                    "expected " + FIELD_COUNT + " fields but found " + fields.length);
        }
        String driverId = fields[0];
        String tripId = fields[1];
        long fare = parseFare(fields[3]);
        return switch (parseType(fields[2])) {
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
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new MalformedRecordException("fare is not a whole number: '" + text + "'", e);
        }
    }
}