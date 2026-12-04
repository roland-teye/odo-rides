package com.amalitech.odorides.tally;

public class DuplicateTripException extends RuntimeException {

    public DuplicateTripException(String message) {
        super(message);
    }

    public DuplicateTripException(String message, Throwable cause) {
        super(message, cause);
    }
}
