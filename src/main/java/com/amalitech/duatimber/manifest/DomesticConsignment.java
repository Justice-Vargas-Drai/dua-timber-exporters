package com.amalitech.duatimber.manifest;

/** A domestic delivery. */
public record DomesticConsignment(String vesselId, String containerId, long weightKg)
        implements Consignment {
}
