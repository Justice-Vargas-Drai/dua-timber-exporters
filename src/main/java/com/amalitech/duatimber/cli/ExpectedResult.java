package com.amalitech.duatimber.cli;

import com.amalitech.duatimber.tally.Tally;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** The known correct answer for the sample data, as written by {@code generate}. */
record ExpectedResult(long totalWeightKg, long overweightContainers, int overweightFlags) {

    static ExpectedResult read(Path file) throws IOException {
        String[] fields = Files.readString(file).trim().split(",");
        return new ExpectedResult(Long.parseLong(fields[0]), Long.parseLong(fields[1]),
                Integer.parseInt(fields[2]));
    }

    boolean matches(Tally tally) {
        return tally.totalWeightKg() == totalWeightKg
                && tally.overweightContainers() == overweightContainers
                && tally.overweightFlags().size() == overweightFlags;
    }

    String describeMismatch(Tally tally) {
        return "grand " + tally.totalWeightKg() + " (expected " + totalWeightKg + ")"
                + ", overweight containers " + tally.overweightContainers()
                + " (expected " + overweightContainers + ")"
                + ", overweight flags " + tally.overweightFlags().size()
                + " (expected " + overweightFlags + ")";
    }
}
