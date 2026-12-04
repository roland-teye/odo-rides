package com.amalitech.odorides.tally;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.amalitech.odorides.logs.LogDirectory;
import com.amalitech.odorides.trip.MalformedRecordException;

class TallyJobTest {

    private static final long EARNINGS_PER_FILE = 100;
    private static final long POOL_FARES_PER_FILE = 10;
    private static final int FILE_COUNT = 20;
    private static final int PARALLEL_FILES = 4;
    private static final long PARALLEL_WAIT_SECONDS = 10;

    @TempDir
    Path logFolder;

    @Test
    void mergesTheResultOfEveryFile() throws Exception {
        createLogFiles("a.log", "b.log", "c.log");

        TallyResult result = jobWith(TallyJobTest::resultFor).run(2);

        assertEquals(Map.of("DRIVER_01", 300L), result.earningsByDriver());
        assertEquals(30, result.poolFares());
        assertEquals(Set.of("note for a.log", "note for b.log", "note for c.log"),
                result.poolNotes());
    }

    @Test
    void givesTheSameAnswerOnOneOrManyThreads() throws Exception {
        for (int file = 0; file < FILE_COUNT; file++) {
            createLogFiles("trips_" + file + ".log");
        }
        TallyJob job = jobWith(TallyJobTest::resultFor);
        TallyResult singleThreaded = job.run(1);

        for (int threads : new int[] {2, 4, 16, 64}) {
            assertEquals(singleThreaded, job.run(threads), "on " + threads + " threads");
        }
    }

    @Test
    void talliesFilesInParallel() throws Exception {
        createLogFiles("a.log", "b.log", "c.log", "d.log");
        CyclicBarrier allFilesStarted = new CyclicBarrier(PARALLEL_FILES);

        // Each file waits until all four are being tallied at once: a serial job times out.
        TallyResult result = jobWith(logFile -> {
            awaitTheOthers(allFilesStarted);
            return resultFor(logFile);
        }).run(PARALLEL_FILES);

        assertEquals(4 * POOL_FARES_PER_FILE, result.poolFares());
    }

    @Test
    void failsTheWholeJobWhenOneFileCannotBeRead() throws Exception {
        createLogFiles("a.log", "b.log", "c.log");
        TallyJob job = jobWith(logFile -> {
            if (logFile.endsWith("b.log")) {
                throw new IOException("could not read b.log");
            }
            return resultFor(logFile);
        });

        ExecutionException failure = assertThrows(ExecutionException.class, () -> job.run(4));

        assertInstanceOf(IOException.class, failure.getCause());
        assertEquals("could not read b.log", failure.getCause().getMessage());
    }

    @Test
    void failsTheWholeJobWhenOneFileHasAMalformedRecord() throws Exception {
        createLogFiles("a.log", "b.log");
        TallyJob job = jobWith(logFile -> {
            throw new MalformedRecordException("b.log:3: unknown trip type 'UNKNOWN'");
        });

        ExecutionException failure = assertThrows(ExecutionException.class, () -> job.run(4));

        assertInstanceOf(MalformedRecordException.class, failure.getCause());
    }

    @Test
    void failsTheWholeJobWhenTheSameTripIsInTwoFiles() throws Exception {
        createLogFiles("a.log", "b.log");
        TallyJob job = jobWith(logFile -> new TallyResult(Map.of("DRIVER_01", EARNINGS_PER_FILE),
                0, Set.of(), Map.of("T1", logFile)));

        DuplicateTripException failure =
                assertThrows(DuplicateTripException.class, () -> job.run(4));

        assertEquals("trip T1 is in both " + logFolder.resolve("a.log") + " and "
                + logFolder.resolve("b.log") + " (1 repeated trips in all)", failure.getMessage());
    }

    @Test
    void failsWhenTheLogFolderIsMissing() {
        TallyJob job = new TallyJob(
                new LogDirectory(logFolder.resolve("missing")), TallyJobTest::resultFor);

        assertThrows(IOException.class, () -> job.run(4));
    }

    @Test
    void givesAnEmptyResultForAFolderWithNoLogs() throws Exception {
        assertEquals(TallyResult.empty(), jobWith(TallyJobTest::resultFor).run(4));
    }

    private TallyJob jobWith(FileTallier fileTallier) {
        return new TallyJob(new LogDirectory(logFolder), fileTallier);
    }

    private void createLogFiles(String... names) throws IOException {
        for (String name : names) {
            Files.createFile(logFolder.resolve(name));
        }
    }

    private static TallyResult resultFor(Path logFile) {
        String fileName = logFile.getFileName().toString();
        return new TallyResult(Map.of("DRIVER_01", EARNINGS_PER_FILE), POOL_FARES_PER_FILE,
                Set.of("note for " + fileName), Map.of("trip in " + fileName, logFile));
    }

    private static void awaitTheOthers(CyclicBarrier barrier) throws IOException {
        try {
            barrier.await(PARALLEL_WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted while waiting for the other files", e);
        } catch (BrokenBarrierException | TimeoutException e) {
            throw new IOException("the files were not tallied in parallel", e);
        }
    }
}
