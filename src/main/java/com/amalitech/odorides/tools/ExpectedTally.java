package com.amalitech.odorides.tools;

public record ExpectedTally(long grandTotal, long poolFares, int poolNoteCount) {

    String toFileContent() {
        return grandTotal + "," + poolFares + "," + poolNoteCount + "\n";
    }
}