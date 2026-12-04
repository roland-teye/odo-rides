package com.amalitech.odorides.tools;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.odorides.logs.FileLogOpener;
import com.amalitech.odorides.logs.LogDirectory;
import com.amalitech.odorides.tally.LogFileTallier;
import com.amalitech.odorides.tally.TallyJob;
import com.amalitech.odorides.tally.TallyResult;
import com.amalitech.odorides.trip.TripParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DataGeneratorTest {

    private static final int GENERATED_FILES = 150;
    private static final int TALLY_THREADS = 8;

    @TempDir
    Path folder;

    @Test
    void writesOneLogFilePerGeneratedFile() throws Exception {
        DataGenerator generator = new DataGenerator(folder);

        generator.generate();

        assertEquals(GENERATED_FILES, generator.fileCount());
        assertEquals(GENERATED_FILES, new LogDirectory(folder).logFiles().size());
    }

    @Test
    void writesTheSameFilesEveryTime() throws Exception {
        Path firstFolder = folder.resolve("first");
        Path secondFolder = folder.resolve("second");
        new DataGenerator(firstFolder).generate();
        new DataGenerator(secondFolder).generate();

        List<Path> firstFiles = new LogDirectory(firstFolder).logFiles();
        for (Path firstFile : firstFiles) {
            Path secondFile = secondFolder.resolve(firstFile.getFileName());
            assertArrayEquals(Files.readAllBytes(firstFile), Files.readAllBytes(secondFile),
                    firstFile.getFileName() + " differs");
        }
    }

    @Test
    void writesTheExpectedAnswerBesideTheLogs() throws Exception {
        ExpectedTally expected = new DataGenerator(folder).generate();

        assertEquals(expected, ExpectedTally.readFrom(folder));
    }

    @Test
    void itsExpectedAnswerMatchesTallyingTheLogsItWrote() throws Exception {
        ExpectedTally expected = new DataGenerator(folder).generate();

        TallyResult result = new TallyJob(new LogDirectory(folder),
                new LogFileTallier(new FileLogOpener(), new TripParser())).run(TALLY_THREADS);

        assertEquals(expected.grandTotal(), result.grandTotal());
        assertEquals(expected.poolFares(), result.poolFares());
        assertEquals(expected.poolNoteCount(), result.poolNotes().size());
    }

    @Test
    void replacesOldLogFilesButKeepsOtherFiles() throws Exception {
        Path oldLog = Files.createFile(folder.resolve("trips_999_h99.log"));
        Path otherFile = Files.createFile(folder.resolve("notes.txt"));

        new DataGenerator(folder).generate();

        assertFalse(Files.exists(oldLog), "old log file was not removed");
        assertTrue(Files.exists(otherFile), "a file that is not a log was removed");
    }
}
