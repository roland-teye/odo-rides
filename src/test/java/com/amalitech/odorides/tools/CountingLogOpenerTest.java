package com.amalitech.odorides.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.amalitech.odorides.logs.LogOpener;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class CountingLogOpenerTest {

    private static final Path LOG_FILE = Path.of("trips.log");
    private static final int THREADS = 16;
    private static final int READERS_PER_THREAD = 500;

    private final CountingLogOpener countingOpener =
            new CountingLogOpener(logFile -> new BufferedReader(new StringReader("a line")));

    @Test
    void countsEveryReaderItOpens() throws IOException {
        countingOpener.open(LOG_FILE);
        countingOpener.open(LOG_FILE);

        assertEquals(2, countingOpener.opened());
        assertEquals(0, countingOpener.closed());
    }

    @Test
    void countsEveryReaderThatIsClosed() throws IOException {
        countingOpener.open(LOG_FILE).close();

        assertEquals(1, countingOpener.closed());
    }

    @Test
    void readsThroughToTheWrappedOpener() throws IOException {
        try (BufferedReader reader = countingOpener.open(LOG_FILE)) {
            assertEquals("a line", reader.readLine());
        }
    }

    @Test
    void doesNotCountAnOpenThatFailed() {
        LogOpener failingOpener = logFile -> {
            throw new IOException("no such file");
        };
        CountingLogOpener counting = new CountingLogOpener(failingOpener);

        assertThrows(IOException.class, () -> counting.open(LOG_FILE));

        assertEquals(0, counting.opened());
    }

    @Test
    void countsCorrectlyWhenManyThreadsOpenAndCloseAtOnce() throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(THREADS)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int thread = 0; thread < THREADS; thread++) {
                futures.add(executor.submit(this::openAndCloseManyReaders));
            }
            for (Future<?> future : futures) {
                future.get();
            }
        }

        assertEquals(THREADS * READERS_PER_THREAD, countingOpener.opened());
        assertEquals(THREADS * READERS_PER_THREAD, countingOpener.closed());
    }

    private Void openAndCloseManyReaders() throws IOException {
        for (int reader = 0; reader < READERS_PER_THREAD; reader++) {
            countingOpener.open(LOG_FILE).close();
        }
        return null;
    }
}
