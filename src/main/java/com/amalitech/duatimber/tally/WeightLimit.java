package com.amalitech.duatimber.tally;

/** A legal weight limit and the kind of consignment it applies to, as named in reports. */
public record WeightLimit(String consignmentKind, long kilograms) {

    /** Describes the limit as the report shows it, for example "export limit 26000". */
    public String describe() {
        return consignmentKind + " limit " + kilograms;
    }
}
