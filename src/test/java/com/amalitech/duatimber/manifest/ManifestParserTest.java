package com.amalitech.duatimber.manifest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ManifestParserTest {
    private final ManifestParser parser = new ManifestParser();

    @Test
    void parsesDomesticConsignment() {
        Consignment parsed = parser.parse("VESSEL_001,DUA001-03,DOMESTIC,19325");

        assertEquals(new DomesticConsignment("VESSEL_001", "DUA001-03", 19_325), parsed);
    }

    @Test
    void parsesExportConsignment() {
        Consignment parsed = parser.parse("VESSEL_001,DUA001-01,EXPORT,24363");

        assertEquals(new ExportConsignment("VESSEL_001", "DUA001-01", 24_363), parsed);
    }

    @Test
    void rejectsUnknownConsignmentType() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> parser.parse("VESSEL_001,DUA001-01,TRANSHIPMENT,24363"));

        assertEquals("unknown consignment type 'TRANSHIPMENT'", error.getMessage());
    }

    @Test
    void rejectsLineWithMissingField() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> parser.parse("VESSEL_001,DUA001-01,EXPORT"));

        assertEquals("expected 4 fields but found 3", error.getMessage());
    }

    @Test
    void rejectsWeightThatIsNotAWholeNumber() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> parser.parse("VESSEL_001,DUA001-01,EXPORT,24.5"));

        assertEquals("weight '24.5' is not a whole number of kilograms", error.getMessage());
    }
}
