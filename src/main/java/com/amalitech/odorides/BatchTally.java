package com.amalitech.odorides;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;

import com.amalitech.odorides.logs.FileLogOpener;
import com.amalitech.odorides.logs.LogDirectory;
import com.amalitech.odorides.logs.LogOpener;
import com.amalitech.odorides.tally.LogFileTallier;
import com.amalitech.odorides.tally.TallyJob;
import com.amalitech.odorides.tally.TallyReport;
import com.amalitech.odorides.tools.DataGenerator;
import com.amalitech.odorides.tools.ExpectedTally;
import com.amalitech.odorides.tools.GenerationReport;
import com.amalitech.odorides.tools.StressTest;
import com.amalitech.odorides.trip.TripParser;

public class BatchTally {

    private static final Path DATA_DIRECTORY = Path.of("data");
    private static final String DEFAULT_COMMAND = "run";
    private static final int RUN_THREADS = 8;
    private static final int DEFAULT_STRESS_RUNS = 200;
    private static final int DEFAULT_STRESS_THREADS = 16;
    private static final int RUNS_POSITION = 1;
    private static final int THREADS_POSITION = 2;

    private final Path dataDirectory;
    private final PrintStream out;

    BatchTally(Path dataDirectory, PrintStream out) {
        this.dataDirectory = dataDirectory;
        this.out = out;
    }

    public static void main(String[] args)
            throws IOException, InterruptedException, ExecutionException {
        new BatchTally(DATA_DIRECTORY, System.out).execute(new Arguments(args));
    }

    void execute(Arguments arguments)
            throws IOException, InterruptedException, ExecutionException {
        switch (arguments.commandOr(DEFAULT_COMMAND)) {
            case "generate" -> generate();
            case "stress" -> stress(stressPlan(arguments));
            default -> runOnce();
        }
    }

    private void runOnce() throws IOException, InterruptedException, ExecutionException {
        new TallyReport(out).print(newTallyJob(new FileLogOpener()).run(RUN_THREADS));
    }

    private void generate() throws IOException {
        DataGenerator generator = new DataGenerator(dataDirectory);
        ExpectedTally expected = generator.generate();
        new GenerationReport(out).print(generator.fileCount(), expected);
    }

    private void stress(StressTest.Plan plan) throws IOException, InterruptedException {
        ExpectedTally expected = ExpectedTally.readFrom(dataDirectory);
        new StressTest(this::newTallyJob, expected, out).run(plan);
    }

    private static StressTest.Plan stressPlan(Arguments arguments) {
        return new StressTest.Plan(
                arguments.positiveIntOr(RUNS_POSITION, "runs", DEFAULT_STRESS_RUNS),
                arguments.positiveIntOr(THREADS_POSITION, "threads", DEFAULT_STRESS_THREADS));
    }

    private TallyJob newTallyJob(LogOpener logOpener) {
        LogDirectory logDirectory = new LogDirectory(dataDirectory);
        return new TallyJob(logDirectory, new LogFileTallier(logOpener, new TripParser()));
    }
}