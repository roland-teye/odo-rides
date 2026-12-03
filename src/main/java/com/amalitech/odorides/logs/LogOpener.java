package com.amalitech.odorides.logs;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;

/** Opens a trip log for reading. The caller must close the reader. */
public interface LogOpener {

    BufferedReader open(Path logFile) throws IOException;
}