package com.amalitech.odorides.logs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LogDirectoryTest {

    @TempDir
    Path folder;

    @Test
    void listsOnlyLogFiles() throws IOException {
        createFiles("trips_001.log", "EXPECTED.txt", "notes.md", "trips_002.log");

        assertEquals(List.of(folder.resolve("trips_001.log"), folder.resolve("trips_002.log")),
                new LogDirectory(folder).logFiles());
    }

    @Test
    void listsLogFilesInNameOrder() throws IOException {
        createFiles("c.log", "a.log", "b.log");

        assertEquals(List.of(folder.resolve("a.log"), folder.resolve("b.log"),
                folder.resolve("c.log")), new LogDirectory(folder).logFiles());
    }

    @Test
    void listsNothingForAnEmptyFolder() throws IOException {
        assertEquals(List.of(), new LogDirectory(folder).logFiles());
    }

    @Test
    void failsWhenTheFolderIsMissing() {
        LogDirectory missing = new LogDirectory(folder.resolve("missing"));

        assertThrows(NoSuchFileException.class, missing::logFiles);
    }

    private void createFiles(String... names) throws IOException {
        for (String name : names) {
            Files.createFile(folder.resolve(name));
        }
    }
}
