package com.amalitech.odorides.tools;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public class DataGenerator {

    private static final long SEED = 42;
    private static final int FILE_COUNT = 150;
    private static final int RECORDS_PER_FILE = 60;
    private static final int DRIVER_COUNT = 12;
    private static final int FIRST_HOUR = 6;
    private static final int HOURS_IN_SERVICE = 15;
    private static final int MIN_FARE = 1500;
    private static final int FARE_SPREAD = 6000;
    private static final int POOL_ONE_IN = 14;
    private static final int STANDARD_DRIVER_PERCENT = 80;
    private static final int POOL_DRIVER_PERCENT = 70;
    private static final String LOG_GLOB = "*.log";
    private static final String EXPECTED_FILE_NAME = "EXPECTED.txt";

    private final Path dataDirectory;
    private final Random random = new Random(SEED);
    private final ExpectedBuilder expected = new ExpectedBuilder();

    public DataGenerator(Path dataDirectory) {
        this.dataDirectory = dataDirectory;
    }

    public int fileCount() {
        return FILE_COUNT;
    }

    public ExpectedTally generate() throws IOException {
        Files.createDirectories(dataDirectory);
        deleteExistingLogs();
        for (int fileIndex = 0; fileIndex < FILE_COUNT; fileIndex++) {
            writeLogFile(fileIndex);
        }
        ExpectedTally expectedTally = expected.build();
        Files.writeString(dataDirectory.resolve(EXPECTED_FILE_NAME),
                expectedTally.toFileContent());
        return expectedTally;
    }

    private void deleteExistingLogs() throws IOException {
        try (DirectoryStream<Path> logs = Files.newDirectoryStream(dataDirectory, LOG_GLOB)) {
            for (Path log : logs) {
                Files.delete(log);
            }
        }
    }

    private void writeLogFile(int fileIndex) throws IOException {
        StringBuilder content = new StringBuilder();
        for (int recordIndex = 0; recordIndex < RECORDS_PER_FILE; recordIndex++) {
            content.append(nextRecord(fileIndex, recordIndex).toLine());
        }
        Files.writeString(dataDirectory.resolve(logFileName(fileIndex)), content.toString());
    }

    private LogRecord nextRecord(int fileIndex, int recordIndex) {
        String driverId = String.format("DRIVER_%02d", random.nextInt(DRIVER_COUNT) + 1);
        String tripId = String.format("T%03d-%02d", fileIndex + 1, recordIndex + 1);
        long fare = MIN_FARE + random.nextInt(FARE_SPREAD);
        if (random.nextInt(POOL_ONE_IN) == 0) {
            expected.addPoolTrip(tripId, driverId, fare);
            return new LogRecord(driverId, tripId, "POOL", fare);
        }
        expected.addStandardTrip(fare);
        return new LogRecord(driverId, tripId, "STANDARD", fare);
    }

    private String logFileName(int fileIndex) {
        int hour = fileIndex % HOURS_IN_SERVICE + FIRST_HOUR;
        return String.format("trips_%03d_h%02d.log", fileIndex + 1, hour);
    }

    private record LogRecord(String driverId, String tripId, String type, long fare) {

        String toLine() {
            return driverId + "," + tripId + "," + type + "," + fare + "\n";
        }
    }

    private static final class ExpectedBuilder {

        private long grandTotal;
        private long poolFares;
        private final Set<String> poolNotes = new HashSet<>();

        void addStandardTrip(long fare) {
            grandTotal += fare * STANDARD_DRIVER_PERCENT / 100;
        }

        void addPoolTrip(String tripId, String driverId, long fare) {
            grandTotal += fare * POOL_DRIVER_PERCENT / 100;
            poolFares += fare;
            poolNotes.add("Pool trip " + tripId + " for " + driverId + ": fare " + fare
                    + ", driver share " + POOL_DRIVER_PERCENT + "%");
        }

        ExpectedTally build() {
            return new ExpectedTally(grandTotal, poolFares, poolNotes.size());
        }
    }
}