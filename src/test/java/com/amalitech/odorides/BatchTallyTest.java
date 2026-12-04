package com.amalitech.odorides;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.odorides.logs.LogDirectory;
import com.amalitech.odorides.tally.DuplicateTripException;
import com.amalitech.odorides.tools.DataGenerator;
import com.amalitech.odorides.tools.ExpectedTally;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Runs each command end to end, against data generated into a temporary folder. */
class BatchTallyTest {

    private static final Path COMMITTED_DATA = Path.of("data");

    @TempDir
    Path dataFolder;

    private final ByteArrayOutputStream output = new ByteArrayOutputStream();

    @Test
    void runPrintsTheReportWithTheExpectedTotals() throws Exception {
        ExpectedTally expected = new DataGenerator(dataFolder).generate();

        execute("run");

        assertTrue(printed().contains("Pool fares collected: " + expected.poolFares()
                + " (" + expected.poolNoteCount() + " pool trips)"), printed());
        assertTrue(printed().endsWith("Total paid to drivers: " + expected.grandTotal()
                + System.lineSeparator()), printed());
    }

    @Test
    void runsTheJobWhenNoCommandIsGiven() throws Exception {
        new DataGenerator(dataFolder).generate();
        execute("run");
        String runOutput = printed();
        output.reset();

        execute();

        assertEquals(runOutput, printed());
    }

    @Test
    void runsTheJobForAnUnknownCommand() throws Exception {
        new DataGenerator(dataFolder).generate();
        execute("run");
        String runOutput = printed();
        output.reset();

        execute("bogus");

        assertEquals(runOutput, printed());
    }

    @Test
    void runRefusesToPayWhenALogFileIsDeliveredTwice() throws Exception {
        new DataGenerator(dataFolder).generate();
        Files.copy(dataFolder.resolve("trips_001_h06.log"),
                dataFolder.resolve("trips_001_h06_resent.log"));

        assertThrows(DuplicateTripException.class, () -> execute("run"));

        assertEquals("", printed());
    }

    @Test
    void generateWritesTheDataAndPrintsWhatItWrote() throws Exception {
        execute("generate");

        assertEquals(150, new LogDirectory(dataFolder).logFiles().size());
        ExpectedTally expected = ExpectedTally.readFrom(dataFolder);
        assertEquals("Generated 150 files. Expected: grand total " + expected.grandTotal()
                + ", pool fares " + expected.poolFares() + ", " + expected.poolNoteCount()
                + " pool settlement notes." + System.lineSeparator(), printed());
    }

    @Test
    void stressRunsTheJobAsManyTimesAsAskedOnTheThreadsAsked() throws Exception {
        new DataGenerator(dataFolder).generate();

        execute("stress", "5", "4");

        assertEquals("--- 5 runs on 4 threads: 0 wrong, 5 correct", printedLines().get(0));
    }

    @Test
    void stressRejectsABadNumberBeforeRunningAnything() {
        assertThrows(IllegalArgumentException.class, () -> execute("stress", "0"));
        assertEquals("", printed());
    }

    @Test
    void mainRunsTheJobOnTheCommittedSampleData() throws Exception {
        ExpectedTally expected = ExpectedTally.readFrom(COMMITTED_DATA);
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
        try {
            BatchTally.main(new String[] {"run"});
        } finally {
            System.setOut(originalOut);
        }

        assertTrue(printed().endsWith("Total paid to drivers: " + expected.grandTotal()
                + System.lineSeparator()), printed());
    }

    private void execute(String... args) throws Exception {
        PrintStream out = new PrintStream(output, true, StandardCharsets.UTF_8);
        new BatchTally(dataFolder, out).execute(new Arguments(args));
    }

    private String printed() {
        return output.toString(StandardCharsets.UTF_8);
    }

    private List<String> printedLines() {
        return printed().lines().toList();
    }
}
