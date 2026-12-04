package com.amalitech.duatimber.tally;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.amalitech.duatimber.manifest.MalformedManifestException;
import com.amalitech.duatimber.manifest.ReaderCounter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TallyJobTest {
    private static final int THREADS = 4;

    private final ReaderCounter readerCounter = new ReaderCounter();
    private final TallyJob job = TallyJob.create(readerCounter);

    @TempDir
    Path directory;

    @Test
    void combinesEveryManifestInTheDirectory() throws IOException {
        write("VESSEL_001", "VESSEL_001,DUA001-01,EXPORT,27000\n");
        write("VESSEL_002", "VESSEL_002,DUA002-01,DOMESTIC,20000\n");

        Tally tally = job.run(directory, THREADS);

        assertAll(
                () -> assertEquals(47_000L, tally.totalWeightKg()),
                () -> assertEquals(1, tally.overweightContainers()),
                () -> assertEquals(2, readerCounter.closed()));
    }

    @Test
    void stopsWithTheFailingManifestInsteadOfReportingAPartialTally() throws IOException {
        write("VESSEL_001", "VESSEL_001,DUA001-01,EXPORT,27000\n");
        Path broken = write("VESSEL_002", "VESSEL_002,DUA002-01,TRANSHIPMENT,20000\n");

        TallyFailedException error = assertThrows(TallyFailedException.class,
                () -> job.run(directory, THREADS));

        assertAll(
                () -> assertEquals("Tally stopped: " + broken
                        + " line 1: unknown consignment type 'TRANSHIPMENT'", error.getMessage()),
                () -> assertInstanceOf(MalformedManifestException.class, error.getCause()));
    }

    @Test
    void rejectsFewerThanOneThread() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> job.run(directory, 0));

        assertEquals("threads must be at least 1 but was 0", error.getMessage());
    }

    private Path write(String vesselId, String content) throws IOException {
        return Files.writeString(directory.resolve(vesselId + "_manifest.log"), content);
    }
}
