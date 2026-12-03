package com.amalitech.odorides.logs;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class LogDirectory {

    private static final String LOG_GLOB = "*.log";

    private final Path directory;

    public LogDirectory(Path directory) {
        this.directory = directory;
    }

    public List<Path> logFiles() throws IOException {
        List<Path> logFiles = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory, LOG_GLOB)) {
            for (Path logFile : stream) {
                logFiles.add(logFile);
            }
        }
        logFiles.sort(Comparator.naturalOrder());
        return logFiles;
    }
}