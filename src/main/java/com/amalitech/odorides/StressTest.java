package com.amalitech.odorides;

import com.amalitech.odorides.logs.FileLogOpener;
import com.amalitech.odorides.tally.TallyJob;
import com.amalitech.odorides.tally.TallyResult;
import com.amalitech.odorides.tools.CountingLogOpener;

import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicInteger;

public class StressTest {

    static void run(int runs, int threads) throws Exception {
        String[] e = Files.readString(BatchTally.DATA.resolve("EXPECTED.txt")).trim().split(",");
        long expGrand = Long.parseLong(e[0]);
        long expScalar = Long.parseLong(e[1]);
        int expWarnings = Integer.parseInt(e[2]);
        AtomicInteger crashedWorkers = new AtomicInteger();

        Thread.setDefaultUncaughtExceptionHandler((t, ex) -> crashedWorkers.incrementAndGet());
        CountingLogOpener countingOpener = new CountingLogOpener(new FileLogOpener());

        int wrong = 0;
        int crashedRuns = 0;
        int failedRuns = 0;
        int shown = 0;

        TallyJob job = BatchTally.newTallyJob(countingOpener);

        for (int i = 0; i < runs; i++) {
            int before = crashedWorkers.get();
            TallyResult tallyResult;
            try {
                tallyResult = job.run(threads);
            } catch (Exception ex) {
                failedRuns++;
                if (shown++ < 10) {
                    System.out.println("run " + i + ": job failed loudly: " + ex);
                }
                continue;
            }
            long grandTotal = tallyResult.grandTotal();
            boolean crashed = crashedWorkers.get() > before;
            boolean bad = grandTotal != expGrand
                    || tallyResult.poolFares() != expScalar
                    || tallyResult.poolNotes().size() != expWarnings;
            if (crashed) {
                crashedRuns++;
            }
            if (bad) {
                wrong++;
            }
            if ((crashed || bad) && shown++ < 10) {
                System.out.println("run " + i + ": grand " + grandTotal + " (expected "
                        + expGrand + "), pool fares " + tallyResult.poolFares() + " (expected "
                        + expScalar + "), pool settlement notes " + tallyResult.poolNotes().size()
                        + " (expected " + expWarnings + ")"
                        + (crashed ? ", a worker thread crashed" : ""));
            }
        }
        System.out.println("--- " + runs + " runs on " + threads + " threads: "
                + wrong + " wrong, " + crashedRuns + " with a crashed worker, "
                + (runs - wrong - failedRuns) + " correct");
        System.out.println("--- log readers opened: " + countingOpener.opened() + ", closed: "
        + countingOpener.closed());
        System.out.println("--- runs that failed loudly (exception from tally): " + failedRuns);
    }
}