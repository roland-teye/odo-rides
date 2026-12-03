package com.amalitech.odorides.tools;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public record ExpectedTally(long grandTotal, long poolFares, int poolNoteCount) {

    private static final String FILE_NAME = "EXPECTED.txt";
    private static final String FIELD_SEPARATOR = ",";
    private static final int GRAND_TOTAL_FIELD = 0;
    private static final int POOL_FARES_FIELD = 1;
    private static final int POOL_NOTE_COUNT_FIELD = 2;

    public static ExpectedTally readFrom(Path dataDirectory) throws IOException {
        String content = Files.readString(dataDirectory.resolve(FILE_NAME));
        String[] fields = content.trim().split(FIELD_SEPARATOR);
        return new ExpectedTally(
                Long.parseLong(fields[GRAND_TOTAL_FIELD]),
                Long.parseLong(fields[POOL_FARES_FIELD]),
                Integer.parseInt(fields[POOL_NOTE_COUNT_FIELD]));
    }

    void writeTo(Path dataDirectory) throws IOException {
        String content = grandTotal + FIELD_SEPARATOR + poolFares + FIELD_SEPARATOR
                + poolNoteCount + "\n";
        Files.writeString(dataDirectory.resolve(FILE_NAME), content);
    }
}