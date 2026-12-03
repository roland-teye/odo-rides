package com.amalitech.odorides.tools;

import com.amalitech.odorides.logs.LogOpener;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

/** Wraps another {@link LogOpener} and counts the readers it opens and closes. */
public class CountingLogOpener implements LogOpener {

    private final LogOpener delegate;
    private final AtomicInteger opened = new AtomicInteger();
    private final AtomicInteger closed = new AtomicInteger();

    public CountingLogOpener(LogOpener delegate) {
        this.delegate = delegate;
    }

    @Override
    public BufferedReader open(Path logFile) throws IOException {
        BufferedReader reader = delegate.open(logFile);
        opened.incrementAndGet();
        return new CountedReader(reader);
    }

    public int opened() {
        return opened.get();
    }

    public int closed() {
        return closed.get();
    }

    private final class CountedReader extends BufferedReader {

        CountedReader(Reader reader) {
            super(reader);
        }

        @Override
        public void close() throws IOException {
            closed.incrementAndGet();
            super.close();
        }
    }
}