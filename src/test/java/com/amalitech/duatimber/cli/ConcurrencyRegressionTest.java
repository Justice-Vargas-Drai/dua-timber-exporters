package com.amalitech.duatimber.cli;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.duatimber.manifest.ReaderCounter;
import com.amalitech.duatimber.tally.Tally;
import com.amalitech.duatimber.tally.TallyJob;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Guards the concurrency fixes: tallies the sample data many times on many threads, as the
 * stress mode does, and fails the build if any run differs from the known answer or leaves a
 * reader open. Before the fixes, 199 of 200 such runs were wrong.
 */
class ConcurrencyRegressionTest {
    private static final Path DATA_DIRECTORY = Path.of("data");
    private static final int RUNS = 200;
    private static final int THREADS = 16;

    private final ReaderCounter readerCounter = new ReaderCounter();
    private final TallyJob job = BatchTally.newTallyJob(readerCounter);

    @Test
    void everyRunUnderLoadMatchesTheKnownAnswer() throws IOException {
        ExpectedResult expected = ExpectedResult.read(DATA_DIRECTORY.resolve("EXPECTED.txt"));

        for (int run = 0; run < RUNS; run++) {
            Tally tally = job.run(DATA_DIRECTORY, THREADS);
            assertTrue(expected.matches(tally),
                    "run " + run + ": " + expected.describeMismatch(tally));
        }
    }

    @Test
    void everyReaderOpenedUnderLoadIsClosed() {
        for (int run = 0; run < RUNS; run++) {
            job.run(DATA_DIRECTORY, THREADS);
        }

        assertAll(
                () -> assertTrue(readerCounter.opened() > 0, "no manifest was read"),
                () -> assertEquals(readerCounter.opened(), readerCounter.closed()));
    }
}
