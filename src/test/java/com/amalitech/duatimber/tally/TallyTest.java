package com.amalitech.duatimber.tally;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TallyTest {

    @Test
    void changingTheInputsAfterwardsDoesNotChangeTheTally() {
        Map<String, Long> totals = new HashMap<>(Map.of("VESSEL_001", 100L));
        Set<String> flags = new LinkedHashSet<>(Set.of("flag A"));
        Tally tally = new Tally(totals, 1, flags);

        totals.put("VESSEL_002", 50L);
        flags.add("flag B");

        assertAll(
                () -> assertEquals(Map.of("VESSEL_001", 100L), tally.vesselTotalsKg()),
                () -> assertEquals(Set.of("flag A"), tally.overweightFlags()));
    }

    @Test
    void plusAddsWeightsOfTheSameVessel() {
        Tally first = new Tally(Map.of("VESSEL_001", 100L), 0, Set.of());
        Tally second = new Tally(Map.of("VESSEL_001", 50L, "VESSEL_002", 70L), 0, Set.of());

        Tally combined = first.plus(second);

        assertAll(
                () -> assertEquals(Map.of("VESSEL_001", 150L, "VESSEL_002", 70L),
                        combined.vesselTotalsKg()),
                () -> assertEquals(220L, combined.totalWeightKg()));
    }

    @Test
    void plusCountsEveryOverweightContainerButKeepsEachFlagOnce() {
        Tally first = new Tally(Map.of(), 1, Set.of("flag A"));
        Tally second = new Tally(Map.of(), 2, Set.of("flag A", "flag B"));

        Tally combined = first.plus(second);

        assertAll(
                () -> assertEquals(3, combined.overweightContainers()),
                () -> assertEquals(Set.of("flag A", "flag B"), combined.overweightFlags()));
    }
}
