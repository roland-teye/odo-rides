package com.amalitech.odorides.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.odorides.logs.LogDirectory;
import com.amalitech.odorides.logs.LogOpener;
import com.amalitech.odorides.tally.DuplicateTripException;
import com.amalitech.odorides.tally.LogFileTallier;
import com.amalitech.odorides.tally.TallyJob;
import com.amalitech.odorides.trip.TripParser;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The regression test for the concurrency defects: many runs, many threads, one right answer. */
class StressTestTest {

    private static final int FILES = 150;
    private static final int MAX_PROBLEMS_SHOWN = 10;

    @TempDir
    Path dataFolder;

    private final ByteArrayOutputStream output = new ByteArrayOutputStream();

    @Test
    void everyRunOnManyThreadsGivesTheExpectedAnswerAndClosesEveryReader() throws Exception {
        ExpectedTally expected = new DataGenerator(dataFolder).generate();

        stressTest(expected).run(new StressTest.Plan(50, 16));

        assertEquals(List.of(
                "--- 50 runs on 16 threads: 0 wrong, 50 correct",
                "--- log readers opened: 7500, closed: 7500",
                "--- runs that failed loudly (exception from tally): 0"), printedLines());
    }

    @Test
    void reportsAWrongGrandTotal() throws Exception {
        ExpectedTally real = new DataGenerator(dataFolder).generate();
        ExpectedTally wrong = new ExpectedTally(1, real.poolFares(), real.poolNoteCount());

        stressTest(wrong).run(new StressTest.Plan(1, 4));

        assertEquals("run 0: grand " + real.grandTotal() + " (expected 1), pool fares "
                + real.poolFares() + " (expected " + real.poolFares() + "), pool settlement notes "
                + real.poolNoteCount() + " (expected " + real.poolNoteCount() + ")",
                printedLines().get(0));
        assertEquals("--- 1 runs on 4 threads: 1 wrong, 0 correct", printedLines().get(1));
    }

    @Test
    void reportsWrongPoolFares() throws Exception {
        ExpectedTally real = new DataGenerator(dataFolder).generate();

        stressTest(new ExpectedTally(real.grandTotal(), 2, real.poolNoteCount()))
                .run(new StressTest.Plan(1, 4));

        assertEquals("--- 1 runs on 4 threads: 1 wrong, 0 correct", printedLines().get(1));
    }

    @Test
    void reportsAWrongPoolNoteCount() throws Exception {
        ExpectedTally real = new DataGenerator(dataFolder).generate();

        stressTest(new ExpectedTally(real.grandTotal(), real.poolFares(), 3))
                .run(new StressTest.Plan(1, 4));

        assertEquals("--- 1 runs on 4 threads: 1 wrong, 0 correct", printedLines().get(1));
    }

    @Test
    void showsOnlyTheFirstTenProblems() throws Exception {
        new DataGenerator(dataFolder).generate();

        stressTest(new ExpectedTally(1, 2, 3)).run(new StressTest.Plan(12, 4));

        List<String> lines = printedLines();
        long problemLines = lines.stream().filter(line -> line.startsWith("run ")).count();
        assertEquals(MAX_PROBLEMS_SHOWN, problemLines);
        assertEquals("--- 12 runs on 4 threads: 12 wrong, 0 correct",
                lines.get(MAX_PROBLEMS_SHOWN));
    }

    @Test
    void countsARunThatFailsAsFailedNotCorrectAndStillClosesEveryReader() throws Exception {
        ExpectedTally expected = new DataGenerator(dataFolder).generate();
        Files.writeString(dataFolder.resolve("trips_001_h06.log"), "DRIVER_01,TX,DELIVERY,100\n",
                StandardOpenOption.APPEND);

        stressTest(expected).run(new StressTest.Plan(2, 4));

        List<String> lines = printedLines();
        assertTrue(lines.get(0).startsWith("run 0: job failed loudly: "
                + "java.util.concurrent.ExecutionException"), lines.get(0));
        assertEquals(List.of(
                "--- 2 runs on 4 threads: 0 wrong, 0 correct",
                "--- log readers opened: " + 2 * FILES + ", closed: " + 2 * FILES,
                "--- runs that failed loudly (exception from tally): 2"),
                lines.subList(2, lines.size()));
    }

    @Test
    void countsARunWithALogFileDeliveredTwiceAsFailed() throws Exception {
        ExpectedTally expected = new DataGenerator(dataFolder).generate();
        Files.copy(dataFolder.resolve("trips_001_h06.log"),
                dataFolder.resolve("trips_001_h06_resent.log"));

        stressTest(expected).run(new StressTest.Plan(2, 4));

        List<String> lines = printedLines();
        assertTrue(lines.get(0).startsWith("run 0: job failed loudly: "
                + DuplicateTripException.class.getName()), lines.get(0));
        assertEquals("--- runs that failed loudly (exception from tally): 2",
                lines.get(lines.size() - 1));
    }

    private StressTest stressTest(ExpectedTally expected) {
        return new StressTest(this::newTallyJob, expected,
                new PrintStream(output, true, StandardCharsets.UTF_8));
    }

    private TallyJob newTallyJob(LogOpener logOpener) {
        return new TallyJob(new LogDirectory(dataFolder),
                new LogFileTallier(logOpener, new TripParser()));
    }

    private List<String> printedLines() {
        return output.toString(StandardCharsets.UTF_8).lines().toList();
    }
}
