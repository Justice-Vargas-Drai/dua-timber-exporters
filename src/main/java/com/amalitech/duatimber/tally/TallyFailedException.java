package com.amalitech.duatimber.tally;

import java.io.Serial;

/** The tally stopped before every manifest was counted, so no report may be produced. */
public class TallyFailedException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;

    public TallyFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
