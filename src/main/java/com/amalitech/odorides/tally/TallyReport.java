package com.amalitech.odorides.tally;

import java.io.PrintStream;
import java.util.TreeMap;

/** Prints a {@link TallyResult} in the format the finance team reads. */
public class TallyReport {

    private final PrintStream out;

    public TallyReport(PrintStream out) {
        this.out = out;
    }

    public void print(TallyResult result) {
        out.println("Earnings per driver (pesewas):");
        new TreeMap<>(result.earningsByDriver())
                .forEach((driver, earnings) -> out.println("  " + driver + ": " + earnings));
        out.println("Pool fares collected: " + result.poolFares()
                + " (" + result.poolNotes().size() + " pool trips)");
        out.println("Total paid to drivers: " + result.grandTotal());
    }
}