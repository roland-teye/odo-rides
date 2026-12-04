package com.amalitech.odorides.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.amalitech.odorides.logs.LogOpener;
import com.amalitech.odorides.tools.CountingLogOpener;
import com.amalitech.odorides.trip.MalformedRecordException;
import com.amalitech.odorides.trip.TripParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LogFileTallierTest {

    private static final Path LOG_FILE = Path.of("trips_007_h12.log");
    private static final String GOOD_LOG = "DRIVER_01,T1,STANDARD,1000\nDRIVER_02,T2,POOL,1000\n";
    private static final String LOG_WITH_BAD_LINE =
            "DRIVER_01,T1,STANDARD,1000\nDRIVER_01,T2,DELIVERY,500\n";

    @Test
    void talliesEveryLineOfTheFile() throws IOException {
        TallyResult expected = new TallyResult(
                Map.of("DRIVER_01", 800L, "DRIVER_02", 700L), 1000,
                Set.of("Pool trip T2 for DRIVER_02: fare 1000, driver share 70%"),
                Map.of("T1", LOG_FILE, "T2", LOG_FILE));

        assertEquals(expected, tallierReading(GOOD_LOG).tally(LOG_FILE));
    }

    @Test
    void givesAnEmptyResultForAnEmptyFile() throws IOException {
        assertEquals(TallyResult.empty(), tallierReading("").tally(LOG_FILE));
    }

    @Test
    void namesTheFileTheLineAndTheRecordOfAMalformedRecord() {
        MalformedRecordException failure = assertThrows(MalformedRecordException.class,
                () -> tallierReading(LOG_WITH_BAD_LINE).tally(LOG_FILE));

        assertEquals("trips_007_h12.log:2: unknown trip type 'DELIVERY'"
                + " (record: DRIVER_01,T2,DELIVERY,500)", failure.getMessage());
    }

    @Test
    void keepsTheParsersFailureAsTheCause() {
        MalformedRecordException failure = assertThrows(MalformedRecordException.class,
                () -> tallierReading(LOG_WITH_BAD_LINE).tally(LOG_FILE));

        assertInstanceOf(MalformedRecordException.class, failure.getCause());
        assertEquals("unknown trip type 'DELIVERY'", failure.getCause().getMessage());
    }

    @Test
    void namesTheFileTheLineAndTheRecordOfARepeatedTrip() {
        String logWithRepeatedTrip = "DRIVER_01,T1,STANDARD,1000\nDRIVER_01,T1,STANDARD,1000\n";

        DuplicateTripException failure = assertThrows(DuplicateTripException.class,
                () -> tallierReading(logWithRepeatedTrip).tally(LOG_FILE));

        assertEquals("trips_007_h12.log:2: trip T1 already appeared earlier in this file"
                + " (record: DRIVER_01,T1,STANDARD,1000)", failure.getMessage());
    }

    @Test
    void namesTheFileWhenItCannotBeOpened() {
        LogOpener failingOpener = logFile -> {
            throw new IOException("disk not mounted");
        };
        LogFileTallier tallier = new LogFileTallier(failingOpener, new TripParser());

        IOException failure = assertThrows(IOException.class, () -> tallier.tally(LOG_FILE));

        assertEquals("could not read trips_007_h12.log", failure.getMessage());
        assertEquals("disk not mounted", failure.getCause().getMessage());
    }

    @Test
    void closesTheReaderAfterASuccessfulTally() throws IOException {
        CountingLogOpener countingOpener = new CountingLogOpener(openerReading(GOOD_LOG));

        new LogFileTallier(countingOpener, new TripParser()).tally(LOG_FILE);

        assertEquals(1, countingOpener.closed());
    }

    @Test
    void closesTheReaderWhenARecordIsMalformed() {
        CountingLogOpener countingOpener = new CountingLogOpener(openerReading(LOG_WITH_BAD_LINE));
        LogFileTallier tallier = new LogFileTallier(countingOpener, new TripParser());

        assertThrows(MalformedRecordException.class, () -> tallier.tally(LOG_FILE));

        assertEquals(1, countingOpener.closed());
    }

    @Test
    void closesTheReaderWhenReadingFails() {
        CountingLogOpener countingOpener =
                new CountingLogOpener(logFile -> new BufferedReader(new FailingReader()));
        LogFileTallier tallier = new LogFileTallier(countingOpener, new TripParser());

        IOException failure = assertThrows(IOException.class, () -> tallier.tally(LOG_FILE));

        assertEquals("could not read trips_007_h12.log", failure.getMessage());
        assertEquals(1, countingOpener.closed());
    }

    private static LogFileTallier tallierReading(String content) {
        return new LogFileTallier(openerReading(content), new TripParser());
    }

    private static LogOpener openerReading(String content) {
        return logFile -> new BufferedReader(new StringReader(content));
    }

    /** A reader whose disk fails on the first read. */
    private static final class FailingReader extends Reader {

        @Override
        public int read(char[] buffer, int offset, int length) throws IOException {
            throw new IOException("bad sector");
        }

        @Override
        public void close() {
        }
    }
}
