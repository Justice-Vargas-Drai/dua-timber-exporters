package com.amalitech.duatimber.cli;

import com.amalitech.duatimber.manifest.ReaderCounter;
import com.amalitech.duatimber.tally.Tally;
import com.amalitech.duatimber.tally.TallyJob;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Dua Timber Exporters' daily manifest tally. Commands: {@code run} prints the day's report,
 * {@code stress [runs] [threads]} checks the tally under load, {@code generate} rewrites the
 * sample data. The manifests are read from {@code data}, or from the directory named by the
 * {@code duatimber.data} system property.
 */
public final class BatchTally {
    private static final System.Logger LOG = System.getLogger(BatchTally.class.getName());
    private static final Path DATA_DIRECTORY =
            Path.of(System.getProperty("duatimber.data", "data"));
    private static final String USAGE = "Usage: run | stress [runs] [threads] | generate";
    private static final int FAILURE_EXIT_CODE = 1;
    private static final int USAGE_EXIT_CODE = 2;
    private static final int REPORT_THREADS = 8;
    private static final int DEFAULT_STRESS_RUNS = 200;
    private static final int DEFAULT_STRESS_THREADS = 16;
    private static final int EXAMPLE_FLAGS_SHOWN = 5;

    private BatchTally() {
    }

    public static void main(String[] args) {
        try {
            dispatch(args);
        } catch (UsageException e) {
            System.err.println(e.getMessage());
            System.exit(USAGE_EXIT_CODE);
        } catch (RuntimeException | IOException e) {
            LOG.log(System.Logger.Level.ERROR, "Batch tally failed; no report was produced", e);
            System.exit(FAILURE_EXIT_CODE);
        }
    }

    private static void dispatch(String[] args) throws IOException {
        String command = args.length > 0 ? args[0] : "run";
        switch (command) {
            case "run" -> printReport(TallyJob.create(new ReaderCounter())
                    .run(DATA_DIRECTORY, REPORT_THREADS));
            case "stress" -> new StressHarness(DATA_DIRECTORY).run(
                    positiveArgument(args, 1, DEFAULT_STRESS_RUNS),
                    positiveArgument(args, 2, DEFAULT_STRESS_THREADS));
            case "generate" -> new SampleDataGenerator(DATA_DIRECTORY).generate();
            default -> throw new UsageException("Unknown command '" + command + "'. " + USAGE);
        }
    }

    private static int positiveArgument(String[] args, int index, int defaultValue) {
        if (args.length <= index) {
            return defaultValue;
        }
        String text = args[index];
        try {
            int value = Integer.parseInt(text);
            if (value < 1) {
                throw new UsageException("Expected a number of at least 1 but got " + value
                        + ". " + USAGE);
            }
            return value;
        } catch (NumberFormatException e) {
            throw new UsageException("Expected a whole number but got '" + text + "'. " + USAGE, e);
        }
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
