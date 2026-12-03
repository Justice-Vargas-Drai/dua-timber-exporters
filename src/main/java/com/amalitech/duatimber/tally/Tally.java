package com.amalitech.duatimber.tally;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Weight loaded per vessel, the number of overweight containers and one flag per overweight
 * container, for one manifest or many. Immutable, so it can be passed between threads safely.
 */
public record Tally(
        Map<String, Long> vesselTotalsKg, long overweightContainers, Set<String> overweightFlags) {

    public static final Tally EMPTY = new Tally(Map.of(), 0, Set.of());

    public Tally {
        vesselTotalsKg = Map.copyOf(vesselTotalsKg);
        overweightFlags = Collections.unmodifiableSet(new LinkedHashSet<>(overweightFlags));
    }

    public long totalWeightKg() {
        return vesselTotalsKg.values().stream().mapToLong(Long::longValue).sum();
    }

    /** Returns a new tally that adds this one and {@code other} together. */
    public Tally plus(Tally other) {
        Map<String, Long> totals = new HashMap<>(vesselTotalsKg);
        other.vesselTotalsKg.forEach((vessel, kg) -> totals.merge(vessel, kg, Long::sum));
        Set<String> flags = new LinkedHashSet<>(overweightFlags);
        flags.addAll(other.overweightFlags);
        return new Tally(totals, overweightContainers + other.overweightContainers, flags);
    }
}
