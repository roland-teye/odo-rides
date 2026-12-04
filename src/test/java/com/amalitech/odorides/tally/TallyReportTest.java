package com.amalitech.odorides.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TallyReportTest {

    private final ByteArrayOutputStream output = new ByteArrayOutputStream();
    private final TallyReport report =
            new TallyReport(new PrintStream(output, true, StandardCharsets.UTF_8));

    @Test
    void printsDriversInNameOrderThenPoolFaresThenTheTotal() {
        report.print(new TallyResult(Map.of("DRIVER_02", 700L, "DRIVER_01", 800L), 1000,
                Set.of("Pool trip T2 for DRIVER_02: fare 1000, driver share 70%"), Map.of()));

        assertEquals(lines(
                "Earnings per driver (pesewas):",
                "  DRIVER_01: 800",
                "  DRIVER_02: 700",
                "Pool fares collected: 1000 (1 pool trips)",
                "Total paid to drivers: 1500"), printed());
    }

    @Test
    void printsZeroTotalsForAnEmptyResult() {
        report.print(TallyResult.empty());

        assertEquals(lines(
                "Earnings per driver (pesewas):",
                "Pool fares collected: 0 (0 pool trips)",
                "Total paid to drivers: 0"), printed());
    }

    private String printed() {
        return output.toString(StandardCharsets.UTF_8);
    }

    private static String lines(String... lines) {
        return String.join(System.lineSeparator(), lines) + System.lineSeparator();
    }
}
