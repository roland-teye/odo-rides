package com.amalitech.odorides.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Guards the one link the compiler cannot check: the trip types read from a log and the
 * kinds of {@link Trip}. The compiler already rejects a {@code TripType} the parser does not
 * handle, and a {@code Trip} the settlement rules do not handle. This test catches a new kind
 * of trip that no log record can produce, or two types that produce the same kind.
 */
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
