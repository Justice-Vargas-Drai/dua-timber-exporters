package com.amalitech.duatimber.cli;

import com.amalitech.duatimber.manifest.ReaderCounter;
import com.amalitech.duatimber.tally.Tally;
import com.amalitech.duatimber.tally.TallyFailedException;
import com.amalitech.duatimber.tally.TallyJob;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.Supplier;

/**
 * Runs the tally many times and compares every result with the known correct answer. A run
 * that fails is counted and shown, never ignored.
 */
class StressHarness {
    private static final String EXPECTED_FILE = "EXPECTED.txt";
    private static final int MAX_PROBLEMS_SHOWN = 10;

    private final Path dataDirectory;
    private int wrongRuns;
    private int failedRuns;

    StressHarness(Path dataDirectory) {
        this.dataDirectory = dataDirectory;
    }

    void run(int runs, int threads) throws IOException {
        ExpectedResult expected = ExpectedResult.read(dataDirectory.resolve(EXPECTED_FILE));
        ReaderCounter readerCounter = new ReaderCounter();
        TallyJob job = BatchTally.newTallyJob(readerCounter);
        wrongRuns = 0;
        failedRuns = 0;
        for (int run = 0; run < runs; run++) {
            checkRun(run, () -> job.run(dataDirectory, threads), expected);
        }
        System.out.println("--- " + runs + " runs on " + threads + " threads: " + wrongRuns
                + " wrong, " + failedRuns + " with a crashed worker, " + (runs - wrongRuns)
                + " correct");
        System.out.println("--- log readers opened: " + readerCounter.opened()
                + ", closed: " + readerCounter.closed());
    }

    private void checkRun(int run, Supplier<Tally> tallyRun, ExpectedResult expected) {
        try {
            Tally tally = tallyRun.get();
            if (!expected.matches(tally)) {
                wrongRuns++;
                showProblem(run, expected.describeMismatch(tally));
            }
        } catch (TallyFailedException e) {
            wrongRuns++;
            failedRuns++;
            showProblem(run, "a worker failed: " + e.getMessage());
        }
    }

    private void showProblem(int run, String problem) {
        if (wrongRuns <= MAX_PROBLEMS_SHOWN) {
            System.out.println("run " + run + ": " + problem);
        }
    }
}
