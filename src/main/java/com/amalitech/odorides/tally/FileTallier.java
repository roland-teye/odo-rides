package com.amalitech.odorides.tally;

import java.io.IOException;
import java.nio.file.Path;

public interface FileTallier {

    TallyResult tally(Path logFile) throws IOException;
}