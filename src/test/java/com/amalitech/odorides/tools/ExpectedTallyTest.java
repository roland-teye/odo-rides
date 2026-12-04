package com.amalitech.odorides.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExpectedTallyTest {

    @TempDir
    Path folder;

    @Test
    void writesOneLineOfThreeCommaSeparatedNumbers() throws IOException {
        new ExpectedTally(31961066, 2916834, 662).writeTo(folder);

        assertEquals("31961066,2916834,662\n", Files.readString(folder.resolve("EXPECTED.txt")));
    }

    @Test
    void readsBackWhatItWrote() throws IOException {
        ExpectedTally expected = new ExpectedTally(31961066, 2916834, 662);
        expected.writeTo(folder);

        assertEquals(expected, ExpectedTally.readFrom(folder));
    }

    @Test
    void readsAFileWithWindowsLineEndings() throws IOException {
        Files.writeString(folder.resolve("EXPECTED.txt"), "1,2,3\r\n");

        assertEquals(new ExpectedTally(1, 2, 3), ExpectedTally.readFrom(folder));
    }

    @Test
    void failsWhenTheFileIsMissing() {
        assertThrows(NoSuchFileException.class, () -> ExpectedTally.readFrom(folder));
    }
}
