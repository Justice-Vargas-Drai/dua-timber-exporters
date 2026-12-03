package com.amalitech.duatimber.tally;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.summingLong;
import static java.util.stream.Collectors.toCollection;

import com.amalitech.duatimber.manifest.Consignment;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Tallies the consignments of one manifest. Holds no state, so any thread can use it. */
public class ManifestTallier {
    private final LegalWeightLimits limits;

    public ManifestTallier(LegalWeightLimits limits) {
        this.limits = limits;
    }

    public Tally tally(List<Consignment> consignments) {
        Map<String, Long> vesselTotals = consignments.stream()
                .collect(groupingBy(Consignment::vesselId, summingLong(Consignment::weightKg)));
        List<Consignment> overweight = consignments.stream()
                .filter(limits::isOverweight)
                .toList();
        Set<String> flags = overweight.stream()
                .map(this::flagFor)
                .collect(toCollection(LinkedHashSet::new));
        return new Tally(vesselTotals, overweight.size(), flags);
    }

    private String flagFor(Consignment consignment) {
        return "Overweight: " + consignment.containerId() + " on " + consignment.vesselId()
                + ", " + consignment.weightKg() + " kg ("
                + limits.limitFor(consignment).describe() + ")";
    }
}
