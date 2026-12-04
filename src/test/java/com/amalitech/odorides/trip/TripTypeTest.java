package com.amalitech.odorides.trip;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class TripTypeTest {

    private final TripParser parser = new TripParser();

    @Test
    void everyTripTypeIsParsedIntoItsOwnKindOfTrip() {
        Set<Class<?>> parsedKinds = Arrays.stream(TripType.values())
                .map(type -> parser.parse("DRIVER_01,T1," + type.name() + ",1000").getClass())
                .collect(Collectors.toSet());

        assertEquals(Set.of(Trip.class.getPermittedSubclasses()), parsedKinds);
    }

    @Test
    void thereIsOneTripTypePerKindOfTrip() {
        assertEquals(Trip.class.getPermittedSubclasses().length, TripType.values().length);
    }
}
