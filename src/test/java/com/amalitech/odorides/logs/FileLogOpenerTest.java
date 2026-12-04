package com.amalitech.odorides.logs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileLogOpenerTest {

    // 0xC3 starts a two-byte UTF-8 character, and 0x28 cannot follow it.
    private static final byte[] INVALID_UTF8 = {(byte) 0xC3, (byte) 0x28};

    @TempDir
    Path folder;

    private final FileLogOpener opener = new FileLogOpener();

    @Test
    void readsTheFileLineByLine() throws IOException {
        Path logFile = folder.resolve("trips.log");
        Files.writeString(logFile, "first line\nsecond line\n", StandardCharsets.UTF_8);

        try (BufferedReader reader = opener.open(logFile)) {
            assertEquals("first line", reader.readLine());
            assertEquals("second line", reader.readLine());
        }
    }

    @Test
    void rejectsBytesThatAreNotUtf8() throws IOException {
        Path logFile = folder.resolve("trips.log");
        Files.write(logFile, INVALID_UTF8);

        try (BufferedReader reader = opener.open(logFile)) {
            assertThrows(MalformedInputException.class, reader::readLine);
        }
    }

    @Test
    void failsWhenTheFileIsMissing() {
        assertThrows(NoSuchFileException.class, () -> opener.open(folder.resolve("missing.log")));
    }
}
