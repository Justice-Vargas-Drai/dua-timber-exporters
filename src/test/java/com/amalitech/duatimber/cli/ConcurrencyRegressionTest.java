package com.amalitech.duatimber.cli;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.duatimber.manifest.ReaderCounter;
import com.amalitech.duatimber.tally.Tally;
import com.amalitech.duatimber.tally.TallyJob;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Guards the concurrency fixes: generates the sample data, tallies it many times on many
 * threads, as the stress mode does, and fails the build if any run differs from the known
 * answer or leaves a reader open. Before the fixes, 199 of 200 such runs were wrong.
 */
class ConcurrencyRegressionTest {
    private static final int RUNS = 200;
    private static final int THREADS = 16;

    private final ReaderCounter readerCounter = new ReaderCounter();
    private final TallyJob job = TallyJob.create(readerCounter);

    @TempDir
    Path dataDirectory;

    @BeforeEach
    void generateSampleData() throws IOException {
        new SampleDataGenerator(dataDirectory).generate();
    }

    @Test
    void everyRunUnderLoadMatchesTheKnownAnswer() throws IOException {
        ExpectedResult expected = ExpectedResult.read(dataDirectory.resolve("EXPECTED.txt"));

        for (int run = 0; run < RUNS; run++) {
            Tally tally = job.run(dataDirectory, THREADS);
            assertTrue(expected.matches(tally),
                    "run " + run + ": " + expected.describeMismatch(tally));
        }
    }

    @Test
    void everyReaderOpenedUnderLoadIsClosed() {
        for (int run = 0; run < RUNS; run++) {
            job.run(dataDirectory, THREADS);
        }

        assertAll(
                () -> assertTrue(readerCounter.opened() > 0, "no manifest was read"),
                () -> assertEquals(readerCounter.opened(), readerCounter.closed()));
    }
}
