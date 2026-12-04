package com.amalitech.duatimber.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.amalitech.duatimber.manifest.DomesticConsignment;
import com.amalitech.duatimber.manifest.ExportConsignment;
import com.amalitech.duatimber.tally.LegalWeightLimits;
import org.junit.jupiter.api.Test;

/** The answer key keeps its own copy of the limits; these tests stop the copies drifting. */
class SampleDataGeneratorTest {
    private final LegalWeightLimits limits = new LegalWeightLimits();

    @Test
    void answerKeyUsesTheLegalDomesticLimit() {
        long legalLimit = limits.limitFor(new DomesticConsignment("V", "C", 0)).kilograms();

        assertEquals(legalLimit, SampleDataGenerator.DOMESTIC_LIMIT_KG);
    }

    @Test
    void answerKeyUsesTheLegalExportLimit() {
        long legalLimit = limits.limitFor(new ExportConsignment("V", "C", 0)).kilograms();

        assertEquals(legalLimit, SampleDataGenerator.EXPORT_LIMIT_KG);
    }
}
