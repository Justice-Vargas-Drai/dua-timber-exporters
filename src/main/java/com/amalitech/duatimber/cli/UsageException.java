package com.amalitech.duatimber.cli;

import java.io.Serial;

/** A command line the tally cannot understand: the user needs the usage, not a stack trace. */
class UsageException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;

    UsageException(String message) {
        super(message);
    }

    UsageException(String message, Throwable cause) {
        super(message, cause);
    }
}
