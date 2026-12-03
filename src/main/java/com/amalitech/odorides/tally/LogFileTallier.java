package com.amalitech.odorides.tally;

import com.amalitech.odorides.logs.LogOpener;
import com.amalitech.odorides.trip.MalformedRecordException;
import com.amalitech.odorides.trip.TripParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;

/** Reads one log file, parses each line into a trip and tallies the trips. */
public class LogFileTallier implements FileTallier {

    private final LogOpener logOpener;
    private final TripParser parser;

    public LogFileTallier(LogOpener logOpener, TripParser parser) {
        this.logOpener = logOpener;
        this.parser = parser;
    }

    @Override
    public TallyResult tally(Path logFile) throws IOException {
        TallyAccumulator accumulator = new TallyAccumulator();
        try (BufferedReader reader = logOpener.open(logFile)) {
            int lineNumber = 0;
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                try {
                    accumulator.add(parser.parse(line));
                } catch (MalformedRecordException e) {
                    throw new MalformedRecordException(logFile + ":" + lineNumber + ": "
                            + e.getMessage() + " (record: " + line + ")", e);
                }
            }
        } catch (IOException e) {
            throw new IOException("could not read " + logFile, e);
        }
        return accumulator.toResult();
    }
}