package com.amalitech.odorides.tally;

import com.amalitech.odorides.logs.LogDirectory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Tallies every log file in parallel and merges the per-file results.
 * It returns a result only if every file was tallied; any failure is thrown to the caller.
 */
public class TallyJob {

    private final LogDirectory logDirectory;
    private final FileTallier fileTallier;

    public TallyJob(LogDirectory logDirectory, FileTallier fileTallier) {
        this.logDirectory = logDirectory;
        this.fileTallier = fileTallier;
    }

    public TallyResult run(int threads)
            throws IOException, InterruptedException, ExecutionException {
        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            return TallyResult.mergeAll(resultsOf(submitAll(executor)));
        }
    }

    private List<Future<TallyResult>> submitAll(ExecutorService executor) throws IOException {
        List<Future<TallyResult>> futures = new ArrayList<>();
        for (Path logFile : logDirectory.logFiles()) {
            futures.add(executor.submit(() -> fileTallier.tally(logFile)));
        }
        return futures;
    }

    private List<TallyResult> resultsOf(List<Future<TallyResult>> futures)
            throws InterruptedException, ExecutionException {
        List<TallyResult> results = new ArrayList<>();
        for (Future<TallyResult> future : futures) {
            results.add(future.get());
        }
        return results;
    }
}