package com.amalitech.duatimber.manifest;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ManifestReaderTest {
    private final ReaderCounter readerCounter = new ReaderCounter();
    private final ManifestReader reader = new ManifestReader(new ManifestParser(), readerCounter);

    @TempDir
    Path directory;

    @Test
    void readsEveryLineAndClosesTheFile() throws IOException {
        Path manifest = write("VESSEL_001,DUA001-01,EXPORT,24363\n"
                + "VESSEL_001,DUA001-02,DOMESTIC,17684\n");

        List<Consignment> consignments = reader.read(manifest);

        assertAll(
                () -> assertEquals(2, consignments.size()),
                () -> assertEquals(1, readerCounter.opened()),
                () -> assertEquals(1, readerCounter.closed()));
    }

    @Test
    void reportsManifestAndLineOfMalformedLine() throws IOException {
        Path manifest = write("VESSEL_001,DUA001-01,EXPORT,24363\nVESSEL_001,DUA001-02\n");

        MalformedManifestException error = assertThrows(MalformedManifestException.class,
                () -> reader.read(manifest));

        assertEquals(manifest + " line 2: expected 4 fields but found 2", error.getMessage());
    }

    @Test
    void closesTheFileWhenALineIsMalformed() throws IOException {
        Path manifest = write("VESSEL_001,DUA001-01,EXPORT,not-a-number\n");

        assertThrows(MalformedManifestException.class, () -> reader.read(manifest));

        assertEquals(readerCounter.opened(), readerCounter.closed());
    }

    @Test
    void reportsManifestThatCannotBeOpened() {
        Path missing = directory.resolve("VESSEL_404_manifest.log");

        UncheckedIOException error = assertThrows(UncheckedIOException.class,
                () -> reader.read(missing));

        assertEquals("Could not read manifest " + missing, error.getMessage());
    }

    private Path write(String content) throws IOException {
        return Files.writeString(directory.resolve("VESSEL_001_manifest.log"), content);
    }
}
