package com.amalitech.duatimber.manifest;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Counts manifest readers opened and closed, so a leak shows as a difference. Every worker
 * updates the same counter, so the counts are atomic.
 */
public class ReaderCounter {
    private final AtomicInteger opened = new AtomicInteger();
    private final AtomicInteger closed = new AtomicInteger();

    public int opened() {
        return opened.get();
    }

    public int closed() {
        return closed.get();
    }

    void recordOpened() {
        opened.incrementAndGet();
    }

    void recordClosed() {
        closed.incrementAndGet();
    }
}
