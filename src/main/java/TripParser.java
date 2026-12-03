class TripParser {

    Trip parse(String line) {
        String[] fields = line.split(",");
        String driverId = fields[0];
        String tripId = fields[1];
        long fare = Long.parseLong(fields[3]);
        return switch (parseType(fields[2], line)) {
            case STANDARD -> new StandardTrip(driverId, tripId, fare);
            case POOL -> new PoolTrip(driverId, tripId, fare);
        };
    }

    private TripType parseType(String text, String line) {
        try {
            return TripType.valueOf(text);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Unknown trip type '" + text + "' in record: " + line, e);
        }
    }
}