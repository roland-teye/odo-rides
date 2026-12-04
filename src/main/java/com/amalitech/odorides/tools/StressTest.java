package com.amalitech.odorides.tools;

import com.amalitech.odorides.logs.FileLogOpener;
import com.amalitech.odorides.logs.LogOpener;
import com.amalitech.odorides.tally.DuplicateTripException;
import com.amalitech.odorides.tally.TallyJob;
import com.amalitech.odorides.tally.TallyResult;

import java.io.IOException;
import java.io.PrintStream;
import java.util.concurrent.ExecutionException;
import java.util.function.Function;

/**
 * Runs the tally job many times and checks every result against the known correct answer.
 * It also counts the log readers that were opened and closed, to show that none leak.
 */
public class StressTest {

    private static final int MAX_PROBLEMS_SHOWN = 10;

    public record Plan(int runs, int threads) {}

    private final Function<LogOpener, TallyJob> jobFactory;
    private final ExpectedTally expected;
    private final PrintStream out;

    public StressTest(
            Function<LogOpener, TallyJob> jobFactory, ExpectedTally expected, PrintStream out) {
        this.jobFactory = jobFactory;
        this.expected = expected;
        this.out = out;
    }

    public void run(Plan plan) throws InterruptedException {
        CountingLogOpener countingOpener = new CountingLogOpener(new FileLogOpener());
        TallyJob job = jobFactory.apply(countingOpener);
        Scoreboard scoreboard = new Scoreboard();
        for (int run = 0; run < plan.runs(); run++) {
            try {
                scoreboard.recordResult(run, job.run(plan.threads()));
            } catch (IOException | ExecutionException | DuplicateTripException failure) {
                scoreboard.recordFailure(run, failure);
            }
        }
        printRunSummary(plan, scoreboard);
        printReaderCounts(countingOpener);
        printFailedRuns(scoreboard);
    }

    private void printRunSummary(Plan plan, Scoreboard scoreboard) {
        int correctRuns = plan.runs() - scoreboard.wrongRuns() - scoreboard.failedRuns();
        out.println("--- " + plan.runs() + " runs on " + plan.threads() + " threads: "
                + scoreboard.wrongRuns() + " wrong, " + correctRuns + " correct");
    }

    private void printReaderCounts(CountingLogOpener countingOpener) {
        out.println("--- log readers opened: " + countingOpener.opened()
                + ", closed: " + countingOpener.closed());
    }

    private void printFailedRuns(Scoreboard scoreboard) {
        out.println("--- runs that failed loudly (exception from tally): "
                + scoreboard.failedRuns());
    }

    /** Keeps the tally of wrong and failed runs, and shows the first few problems. */
    private final class Scoreboard {

        private int wrongRuns;
        private int failedRuns;
        private int problemsSeen;

        void recordResult(int run, TallyResult result) {
            if (isCorrect(result)) {
                return;
            }
            wrongRuns++;
            show("run " + run + ": grand " + result.grandTotal()
                    + " (expected " + expected.grandTotal() + "), pool fares " + result.poolFares()
                    + " (expected " + expected.poolFares() + "), pool settlement notes "
                    + result.poolNotes().size() + " (expected " + expected.poolNoteCount() + ")");
        }

        void recordFailure(int run, Exception failure) {
            failedRuns++;
            show("run " + run + ": job failed loudly: " + failure);
        }

        int wrongRuns() {
            return wrongRuns;
        }

        int failedRuns() {
            return failedRuns;
        }

        private boolean isCorrect(TallyResult result) {
            return result.grandTotal() == expected.grandTotal()
                    && result.poolFares() == expected.poolFares()
                    && result.poolNotes().size() == expected.poolNoteCount();
        }

        private void show(String problem) {
            if (problemsSeen++ < MAX_PROBLEMS_SHOWN) {
                out.println(problem);
            }
        }
    }
}