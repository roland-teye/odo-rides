package com.amalitech.odorides;

import java.util.List;

/** The command-line arguments, read by position: the command first, then its options. */
final class Arguments {

    private static final int COMMAND_POSITION = 0;
    // Nine digits at most, so every match fits in an int.
    private static final String POSITIVE_WHOLE_NUMBER = "[1-9][0-9]{0,8}";

    private final List<String> values;

    Arguments(String[] args) {
        this.values = List.of(args);
    }

    String commandOr(String defaultCommand) {
        return isPresent(COMMAND_POSITION) ? values.get(COMMAND_POSITION) : defaultCommand;
    }

    int positiveIntOr(int position, String name, int defaultValue) {
        if (!isPresent(position)) {
            return defaultValue;
        }
        String value = values.get(position);
        if (!value.matches(POSITIVE_WHOLE_NUMBER)) {
            throw new IllegalArgumentException(
                    name + " must be a whole number from 1 to 999999999, not \"" + value + "\"");
        }
        return Integer.parseInt(value);
    }

    private boolean isPresent(int position) {
        return values.size() > position;
    }
}