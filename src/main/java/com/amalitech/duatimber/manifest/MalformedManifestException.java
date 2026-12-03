package com.amalitech.duatimber.manifest;

import java.io.Serial;
import java.nio.file.Path;

/** A manifest line that cannot be read as a consignment, with where it was found. */
public class MalformedManifestException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;

    private final transient Path manifest;
    private final int lineNumber;

    public MalformedManifestException(Path manifest, int lineNumber, Throwable cause) {
        super(manifest + " line " + lineNumber + ": " + cause.getMessage(), cause);
        this.manifest = manifest;
        this.lineNumber = lineNumber;
    }

    public Path manifest() {
        return manifest;
    }

    public int lineNumber() {
        return lineNumber;
    }
}
