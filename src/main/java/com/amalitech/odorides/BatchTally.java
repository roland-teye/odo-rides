package com.amalitech.odorides;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import com.amalitech.odorides.trip.MalformedRecordException;
import com.amalitech.odorides.trip.TripParser;
import com.amalitech.odorides.tally.TallyAccumulator;
import com.amalitech.odorides.tally.TallyResult;
import com.amalitech.odorides.tools.DataGenerator;
import com.amalitech.odorides.tools.ExpectedTally;

public class BatchTally {

    static final Path DATA = Paths.get("data");

    static final AtomicInteger READERS_OPENED = new AtomicInteger();
    static final AtomicInteger READERS_CLOSED = new AtomicInteger();

    private final TripParser parser = new TripParser();

    public static void main(String[] args) throws Exception {
        String cmd = args.length > 0 ? args[0] : "run";
        switch (cmd) {
            case "generate" -> runGenerate();
            case "stress" -> stress(args.length > 1 ? Integer.parseInt(args[1]) : 200,
                                    args.length > 2 ? Integer.parseInt(args[2]) : 16);
            default -> new BatchTally().runOnce();
        }
    }

    private static void runGenerate() throws IOException {
        DataGenerator generator = new DataGenerator(DATA);
        ExpectedTally expected = generator.generate();
        System.out.println("Generated " + generator.fileCount() + " files. Expected: grand total "
                + expected.grandTotal() + ", pool fares " + expected.poolFares() + ", "
                + expected.poolNoteCount() + " pool settlement notes.");
    }

    TallyResult processFile(Path f) throws IOException {
        TallyAccumulator accumulator = new TallyAccumulator();
        try (BufferedReader r = openLog(f)) {
            int lineNumber = 0;
            String line;
            while ((line = r.readLine()) != null) {
                lineNumber++;
                try {
                    accumulator.add(parser.parse(line));
                } catch (MalformedRecordException e) {
                    throw new MalformedRecordException(f + ":" + lineNumber + ": "
                            + e.getMessage() + " (record: " + line + ")", e);
                }
            }
        } catch (IOException e) {
            throw new IOException("could not read " + f, e);
        }
        return accumulator.toResult();
    }

    TallyResult tally(int threads) throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            List<Future<TallyResult>> futures = new ArrayList<>();
            for (Path logFile : listData()) {
                futures.add(executor.submit(() -> processFile(logFile)));
            }
            TallyResult totalTally = TallyResult.empty();
            for (Future<TallyResult> future : futures) {
                totalTally = totalTally.merge(future.get());
            }
            return totalTally;
        }
    }

    void runOnce() throws Exception {
        TallyResult tallyResult = tally(8);
        System.out.println("Earnings per driver (pesewas):");
        new TreeMap<>(tallyResult.earningsByDriver())
                .forEach((driver, earnings) -> System.out.println("  " + driver + ": " + earnings));
        System.out.println("Pool fares collected: " + tallyResult.poolFares()
                + " (" + tallyResult.poolNotes().size() + " pool trips)");
        System.out.println("Total paid to drivers: " + tallyResult.grandTotal());
    }

    static BufferedReader openLog(Path f) throws IOException {
        InputStream in = Files.newInputStream(f);
        READERS_OPENED.incrementAndGet();
        return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8.newDecoder())) {
            @Override public void close() throws IOException {
                READERS_CLOSED.incrementAndGet();
                super.close();
            }
        };
    }

    static List<Path> listData() throws IOException {
        List<Path> out = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(DATA, "*.log")) {
            for (Path p : ds) out.add(p);
        }
        out.sort(Comparator.naturalOrder());
        return out;
    }

    static void stress(int runs, int threads) throws Exception {
        String[] e = Files.readString(DATA.resolve("EXPECTED.txt")).trim().split(",");
        long expGrand = Long.parseLong(e[0]);
        long expScalar = Long.parseLong(e[1]);
        int expWarnings = Integer.parseInt(e[2]);
        AtomicInteger crashedWorkers = new AtomicInteger();
        Thread.setDefaultUncaughtExceptionHandler((t, ex) -> crashedWorkers.incrementAndGet());
        READERS_OPENED.set(0);
        READERS_CLOSED.set(0);
        int wrong = 0;
        int crashedRuns = 0;
        int failedRuns = 0;
        int shown = 0;
        for (int i = 0; i < runs; i++) {
            int before = crashedWorkers.get();
            BatchTally job = new BatchTally();
            TallyResult tallyResult;
            try {
                tallyResult = job.tally(threads);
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
        System.out.println("--- log readers opened: " + READERS_OPENED.get() + ", closed: "
                + READERS_CLOSED.get());
        System.out.println("--- runs that failed loudly (exception from tally): " + failedRuns);
    }
}
