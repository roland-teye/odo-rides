package com.amalitech.odorides.tools;

import java.io.PrintStream;

public class GenerationReport {

    private final PrintStream out;

    public GenerationReport(PrintStream out) {
        this.out = out;
    }

    public void print(int fileCount, ExpectedTally expected) {
        out.println("Generated " + fileCount + " files. Expected: grand total "
                + expected.grandTotal() + ", pool fares " + expected.poolFares() + ", "
                + expected.poolNoteCount() + " pool settlement notes.");
    }
}