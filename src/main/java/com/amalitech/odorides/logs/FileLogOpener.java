package com.amalitech.odorides.logs;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Opens trip logs from the file system, decoding them strictly as UTF-8. */
public class FileLogOpener implements LogOpener {

    @Override
    public BufferedReader open(Path logFile) throws IOException {
        return Files.newBufferedReader(logFile);
    }
}