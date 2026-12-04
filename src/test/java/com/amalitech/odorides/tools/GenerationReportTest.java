package com.amalitech.odorides.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class GenerationReportTest {

    @Test
    void printsTheFileCountAndTheExpectedAnswer() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(output, true, StandardCharsets.UTF_8);

        new GenerationReport(out).print(150, new ExpectedTally(31961066, 2916834, 662));

        assertEquals("Generated 150 files. Expected: grand total 31961066, pool fares 2916834, "
                + "662 pool settlement notes." + System.lineSeparator(),
                output.toString(StandardCharsets.UTF_8));
    }
}
