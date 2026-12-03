package com.amalitech.duatimber.manifest;

/**
 * One container on a vessel's manifest. The interface is sealed, so the compiler knows every
 * kind of consignment, and a switch over them that misses one does not compile.
 */
public sealed interface Consignment permits DomesticConsignment, ExportConsignment {

    String vesselId();

    String containerId();

    long weightKg();
}
