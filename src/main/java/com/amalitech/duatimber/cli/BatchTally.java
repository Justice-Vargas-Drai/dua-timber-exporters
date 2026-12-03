package com.amalitech.duatimber.cli;

import com.amalitech.duatimber.manifest.ManifestParser;
import com.amalitech.duatimber.manifest.ManifestReader;
import com.amalitech.duatimber.manifest.ReaderCounter;
import com.amalitech.duatimber.tally.LegalWeightLimits;
import com.amalitech.duatimber.tally.ManifestTallier;
import com.amalitech.duatimber.tally.Tally;
import com.amalitech.duatimber.tally.TallyJob;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Dua Timber Exporters' daily manifest tally. Commands: {@code run} prints the day's report,
 * {@code stress [runs] [threads]} checks the tally under load, {@code generate} rewrites the
 * sample data.
 */
public final class BatchTally {
    private static final System.Logger LOG = System.getLogger(BatchTally.class.getName());
    private static final Path DATA_DIRECTORY = Path.of("data");
    private static final int REPORT_THREADS = 8;
    private static final int DEFAULT_STRESS_RUNS = 200;
    private static final int DEFAULT_STRESS_THREADS = 16;
    private static final int EXAMPLE_FLAGS_SHOWN = 5;

    private BatchTally() {
    }

    public static void main(String[] args) {
        try {
            dispatch(args);
        } catch (RuntimeException | IOException e) {
            LOG.log(System.Logger.Level.ERROR, "Batch tally failed; no report was produced", e);
            System.exit(1);
        }
    }

    static TallyJob newTallyJob(ReaderCounter readerCounter) {
        ManifestReader reader = new ManifestReader(new ManifestParser(), readerCounter);
        return new TallyJob(reader, new ManifestTallier(new LegalWeightLimits()));
    }

    private static void dispatch(String[] args) throws IOException {
        String command = args.length > 0 ? args[0] : "run";
        switch (command) {
            case "run" -> printReport(newTallyJob(new ReaderCounter())
                    .run(DATA_DIRECTORY, REPORT_THREADS));
            case "stress" -> new StressHarness(DATA_DIRECTORY).run(
                    intArgument(args, 1, DEFAULT_STRESS_RUNS),
                    intArgument(args, 2, DEFAULT_STRESS_THREADS));
            case "generate" -> new SampleDataGenerator(DATA_DIRECTORY).generate();
            default -> throw new IllegalArgumentException("Unknown command '" + command
                    + "'. Use run, stress [runs] [threads] or generate.");
        }
    }

    private static int intArgument(String[] args, int index, int defaultValue) {
        return args.length > index ? Integer.parseInt(args[index]) : defaultValue;
    }

    private static void printReport(Tally tally) {
        System.out.println(tally.vesselTotalsKg().size() + " vessels loaded, "
                + tally.totalWeightKg() + " kg in total.");
        System.out.println(tally.overweightContainers()
                + " containers over their legal limit, for example:");
        tally.overweightFlags().stream()
                .limit(EXAMPLE_FLAGS_SHOWN)
                .forEach(flag -> System.out.println("  " + flag));
    }
}
