package com.amalitech.duatimber.tally;

import com.amalitech.duatimber.manifest.ManifestParser;
import com.amalitech.duatimber.manifest.ManifestReader;
import com.amalitech.duatimber.manifest.ReaderCounter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Tallies every manifest in a directory on a pool of worker threads. Each worker tallies one
 * manifest on its own; only the calling thread combines the results, so no mutable state is
 * shared between threads.
 */
public class TallyJob {
    private static final String MANIFEST_PATTERN = "*.log";

    private final ManifestReader reader;
    private final ManifestTallier tallier;

    public TallyJob(ManifestReader reader, ManifestTallier tallier) {
        this.reader = reader;
        this.tallier = tallier;
    }

    /** Builds a job with the standard parser and legal limits, counting readers in the counter. */
    public static TallyJob create(ReaderCounter readerCounter) {
        return new TallyJob(new ManifestReader(new ManifestParser(), readerCounter),
                new ManifestTallier(new LegalWeightLimits()));
    }

    /**
     * Tallies every manifest in {@code directory}.
     *
     * @throws IllegalArgumentException if {@code threads} is less than 1
     * @throws TallyFailedException if any manifest cannot be read or tallied
     */
    public Tally run(Path directory, int threads) {
        if (threads < 1) {
            throw new IllegalArgumentException("threads must be at least 1 but was " + threads);
        }
        List<Callable<Tally>> tasks = new ArrayList<>();
        for (Path manifest : listManifests(directory)) {
            tasks.add(() -> tallier.tally(reader.read(manifest)));
        }
        Tally total = Tally.EMPTY;
        for (Future<Tally> result : runAll(tasks, threads)) {
            total = total.plus(await(result));
        }
        return total;
    }

    private List<Future<Tally>> runAll(List<Callable<Tally>> tasks, int threads) {
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            return pool.invokeAll(tasks);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TallyFailedException("Tally interrupted before every manifest was read", e);
        }
    }

    private Tally await(Future<Tally> result) {
        try {
            return result.get();
        } catch (ExecutionException e) {
            throw new TallyFailedException("Tally stopped: " + e.getCause().getMessage(),
                    e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TallyFailedException("Tally interrupted before every manifest was read", e);
        }
    }

    private List<Path> listManifests(Path directory) {
        List<Path> manifests = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, MANIFEST_PATTERN)) {
            files.forEach(manifests::add);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not list manifests in " + directory, e);
        }
        manifests.sort(null);
        return manifests;
    }
}
