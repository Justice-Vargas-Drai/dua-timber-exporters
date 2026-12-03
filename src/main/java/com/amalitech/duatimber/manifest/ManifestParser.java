package com.amalitech.duatimber.manifest;

/** Turns one manifest line, {@code VESSEL,CONTAINER,TYPE,KILOGRAMS}, into a consignment. */
public class ManifestParser {
    private static final String FIELD_SEPARATOR = ",";
    private static final int FIELD_COUNT = 4;

    /**
     * Parses one line.
     *
     * @throws IllegalArgumentException if the line does not have four fields, the weight is not
     *     a whole number, or the consignment type is unknown
     */
    public Consignment parse(String line) {
        String[] fields = line.split(FIELD_SEPARATOR, -1);
        if (fields.length != FIELD_COUNT) {
            throw new IllegalArgumentException(
                    "expected " + FIELD_COUNT + " fields but found " + fields.length);
        }
        String vesselId = fields[0];
        String containerId = fields[1];
        long weightKg = parseWeight(fields[3]);
        return switch (fields[2]) {
            case "DOMESTIC" -> new DomesticConsignment(vesselId, containerId, weightKg);
            case "EXPORT" -> new ExportConsignment(vesselId, containerId, weightKg);
            default -> throw new IllegalArgumentException(
                    "unknown consignment type '" + fields[2] + "'");
        };
    }

    private long parseWeight(String field) {
        try {
            return Long.parseLong(field);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "weight '" + field + "' is not a whole number of kilograms", e);
        }
    }
}
