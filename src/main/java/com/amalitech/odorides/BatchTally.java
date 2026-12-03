package com.amalitech.odorides;

import com.amalitech.odorides.trip.TripParser;
import com.amalitech.odorides.tally.LogFileTallier;
import com.amalitech.odorides.tally.TallyJob;
import com.amalitech.odorides.tally.TallyReport;
import com.amalitech.odorides.tally.TallyResult;
import com.amalitech.odorides.tools.DataGenerator;
import com.amalitech.odorides.tools.ExpectedTally;
import com.amalitech.odorides.logs.FileLogOpener;
import com.amalitech.odorides.logs.LogOpener;
import com.amalitech.odorides.logs.LogDirectory;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;

import com.amalitech.odorides.tools.StressTest;

public class BatchTally {

    static final Path DATA = Paths.get("data");
    static final int DEFAULT_THREADS = 8;

    public static void main(String[] args) throws Exception {
        String cmd = args.length > 0 ? args[0] : "run";
        switch (cmd) {
            case "generate" -> runGenerate();
            case "stress" -> runStress(new StressTest.Plan(
                    args.length > 1 ? Integer.parseInt(args[1]) : 200,
                    args.length > 2 ? Integer.parseInt(args[2]) : 16));
            default -> runOnce();
        }
    }

    private static void runStress(StressTest.Plan plan) throws Exception {
        ExpectedTally expected = ExpectedTally.readFrom(DATA);
        new StressTest(BatchTally::newTallyJob, expected, System.out).run(plan);
    }

    private static void runGenerate() throws IOException {
        DataGenerator generator = new DataGenerator(DATA);
        ExpectedTally expected = generator.generate();
        System.out.println("Generated " + generator.fileCount() + " files. Expected: grand total "
                + expected.grandTotal() + ", pool fares " + expected.poolFares() + ", "
                + expected.poolNoteCount() + " pool settlement notes.");
    }

    private static void runOnce() throws Exception {
        TallyResult tallyResult = newTallyJob(new FileLogOpener()).run(DEFAULT_THREADS);
        new TallyReport(System.out).print(tallyResult);
    }

    private static TallyJob newTallyJob(LogOpener logOpener) {
        LogDirectory logDirectory = new LogDirectory(DATA);
        return new TallyJob(logDirectory, new LogFileTallier(logOpener, new TripParser()));
    }
}