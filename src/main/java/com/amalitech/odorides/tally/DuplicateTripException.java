package com.amalitech.odorides.tally;

/** A trip ID appeared more than once, so paying every record would pay that trip twice. */
public class DuplicateTripException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DuplicateTripException(String message) {
        super(message);
    }

    public DuplicateTripException(String message, Throwable cause) {
        super(message, cause);
    }
}
