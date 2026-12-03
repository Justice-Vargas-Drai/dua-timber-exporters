package com.amalitech.duatimber.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.duatimber.manifest.DomesticConsignment;
import com.amalitech.duatimber.manifest.ExportConsignment;
import org.junit.jupiter.api.Test;

class LegalWeightLimitsTest {
    private final LegalWeightLimits limits = new LegalWeightLimits();

    @Test
    void domesticLimitIs28000Kg() {
        WeightLimit limit = limits.limitFor(new DomesticConsignment("V", "C", 1));

        assertEquals(new WeightLimit("domestic", 28_000), limit);
    }

    @Test
    void exportLimitIs26000Kg() {
        WeightLimit limit = limits.limitFor(new ExportConsignment("V", "C", 1));

        assertEquals(new WeightLimit("export", 26_000), limit);
    }

    @Test
    void containerExactlyAtItsLimitIsNotOverweight() {
        assertFalse(limits.isOverweight(new ExportConsignment("V", "C", 26_000)));
    }

    @Test
    void containerOneKilogramOverItsLimitIsOverweight() {
        assertTrue(limits.isOverweight(new DomesticConsignment("V", "C", 28_001)));
    }
}
