package com.amalitech.duatimber.tally;

import com.amalitech.duatimber.manifest.Consignment;
import com.amalitech.duatimber.manifest.DomesticConsignment;
import com.amalitech.duatimber.manifest.ExportConsignment;

/** The legal weight limit for each kind of consignment. */
public class LegalWeightLimits {
    private static final WeightLimit DOMESTIC_LIMIT = new WeightLimit("domestic", 28_000);
    private static final WeightLimit EXPORT_LIMIT = new WeightLimit("export", 26_000);

    /** Returns the limit that applies to this consignment. */
    public WeightLimit limitFor(Consignment consignment) {
        // No default branch: a new kind of consignment does not compile until it has a limit.
        return switch (consignment) {
            case DomesticConsignment domestic -> DOMESTIC_LIMIT;
            case ExportConsignment export -> EXPORT_LIMIT;
        };
    }

    public boolean isOverweight(Consignment consignment) {
        return consignment.weightKg() > limitFor(consignment).kilograms();
    }
}
