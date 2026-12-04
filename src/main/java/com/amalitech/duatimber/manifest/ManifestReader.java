package com.amalitech.duatimber.manifest;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Reads every consignment from one manifest file, closing the file on every path. */
public class ManifestReader {
    private final ManifestParser parser;
    private final ReaderCounter readerCounter;

    public ManifestReader(ManifestParser parser, ReaderCounter readerCounter) {
        this.parser = parser;
        this.readerCounter = readerCounter;
    }

    /**
     * Reads one manifest.
     *
     * @throws UncheckedIOException if the file cannot be read
     * @throws MalformedManifestException if a line is not a valid consignment
     */
    public List<Consignment> read(Path manifest) {
        try (BufferedReader reader = open(manifest)) {
            return parseLines(manifest, reader);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read manifest " + manifest, e);
        }
    }

    private List<Consignment> parseLines(Path manifest, BufferedReader reader)
            throws IOException {
        List<Consignment> consignments = new ArrayList<>();
        int lineNumber = 0;
        String line;
        while ((line = reader.readLine()) != null) {
            lineNumber++;
            consignments.add(parseLine(manifest, lineNumber, line));
        }
        return consignments;
    }

    private Consignment parseLine(Path manifest, int lineNumber, String line) {
        try {
            return parser.parse(line);
        } catch (IllegalArgumentException e) {
            throw new MalformedManifestException(manifest, lineNumber, e);
        }
    }

    private BufferedReader open(Path manifest) throws IOException {
        BufferedReader file = Files.newBufferedReader(manifest, StandardCharsets.UTF_8);
        readerCounter.recordOpened();
        return new CountedReader(file, readerCounter);
    }

    /** A reader that records its own closing, so a leak shows as opened minus closed. */
    private static final class CountedReader extends BufferedReader {
        private final ReaderCounter readerCounter;

        CountedReader(Reader file, ReaderCounter readerCounter) {
            super(file);
            this.readerCounter = readerCounter;
        }

        @Override
        public void close() throws IOException {
            readerCounter.recordClosed();
            super.close();
        }
    }
}
