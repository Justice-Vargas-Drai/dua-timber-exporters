package com.amalitech.duatimber.tally;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.amalitech.duatimber.manifest.Consignment;
import com.amalitech.duatimber.manifest.DomesticConsignment;
import com.amalitech.duatimber.manifest.ExportConsignment;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ManifestTallierTest {
    private final ManifestTallier tallier = new ManifestTallier(new LegalWeightLimits());

    @Test
    void addsUpWeightPerVessel() {
        Tally tally = tallier.tally(List.of(
                new DomesticConsignment("VESSEL_001", "DUA001-01", 20_000),
                new ExportConsignment("VESSEL_001", "DUA001-02", 21_000)));

        assertEquals(Map.of("VESSEL_001", 41_000L), tally.vesselTotalsKg());
    }

    @Test
    void flagsEachOverweightContainerWithItsLimit() {
        List<Consignment> consignments = List.of(
                new ExportConsignment("VESSEL_002", "DUA002-01", 26_528),
                new DomesticConsignment("VESSEL_002", "DUA002-02", 27_000));

        Tally tally = tallier.tally(consignments);

        assertAll(
                () -> assertEquals(1, tally.overweightContainers()),
                () -> assertEquals(Set.of("Overweight: DUA002-01 on VESSEL_002, 26528 kg"
                        + " (export limit 26000)"), tally.overweightFlags()));
    }
}
