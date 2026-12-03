package com.amalitech.duatimber.manifest;

/** An export consignment. */
public record ExportConsignment(String vesselId, String containerId, long weightKg)
        implements Consignment {
}
