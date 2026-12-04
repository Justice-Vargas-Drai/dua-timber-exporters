package com.amalitech.duatimber.cli;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/** Rewrites the sample manifests and the expected answer that the stress mode checks. */
class SampleDataGenerator {
    private static final int VESSELS = 150;
    private static final int CONTAINERS_PER_VESSEL = 60;
    private static final long RANDOM_SEED = 42;
    private static final int MIN_WEIGHT_KG = 16_000;
    private static final int WEIGHT_RANGE_KG = 10_600;
    // Deliberately not taken from LegalWeightLimits: the expected answer must not share a bug
    // with the code it checks. SampleDataGeneratorTest fails if the two ever disagree.
    static final long DOMESTIC_LIMIT_KG = 28_000;
    static final long EXPORT_LIMIT_KG = 26_000;

    private final Path dataDirectory;
    private final Random random = new Random(RANDOM_SEED);
    private final Set<String> expectedFlags = new HashSet<>();
    private long expectedTotalKg;
    private long expectedOverweight;

    SampleDataGenerator(Path dataDirectory) {
        this.dataDirectory = dataDirectory;
    }

    void generate() throws IOException {
        Files.createDirectories(dataDirectory);
        deleteOldManifests();
        for (int vessel = 1; vessel <= VESSELS; vessel++) {
            writeManifest(String.format("VESSEL_%03d", vessel), vessel);
        }
        Files.writeString(dataDirectory.resolve("EXPECTED.txt"),
                expectedTotalKg + "," + expectedOverweight + "," + expectedFlags.size() + "\n");
        System.out.println("Generated " + VESSELS + " files. Expected: grand total "
                + expectedTotalKg + ", overweight containers " + expectedOverweight + ", "
                + expectedFlags.size() + " overweight flags.");
    }

    private void deleteOldManifests() throws IOException {
        try (DirectoryStream<Path> manifests = Files.newDirectoryStream(dataDirectory, "*.log")) {
            for (Path manifest : manifests) {
                Files.delete(manifest);
            }
        }
    }

    private void writeManifest(String vesselId, int vessel) throws IOException {
        StringBuilder manifest = new StringBuilder();
        for (int container = 1; container <= CONTAINERS_PER_VESSEL; container++) {
            String containerId = String.format("DUA%03d-%02d", vessel, container);
            manifest.append(nextLine(vesselId, containerId)).append('\n');
        }
        Files.writeString(dataDirectory.resolve(vesselId + "_manifest.log"), manifest.toString());
    }

    private String nextLine(String vesselId, String containerId) {
        boolean export = random.nextBoolean();
        long weightKg = MIN_WEIGHT_KG + random.nextInt(WEIGHT_RANGE_KG);
        long limitKg = export ? EXPORT_LIMIT_KG : DOMESTIC_LIMIT_KG;
        expectedTotalKg += weightKg;
        if (weightKg > limitKg) {
            expectedOverweight++;
            expectedFlags.add("Overweight: " + containerId + " on " + vesselId + ", " + weightKg
                    + " kg (" + (export ? "export" : "domestic") + " limit " + limitKg + ")");
        }
        String type = export ? "EXPORT" : "DOMESTIC";
        return vesselId + "," + containerId + "," + type + "," + weightKg;
    }
}
