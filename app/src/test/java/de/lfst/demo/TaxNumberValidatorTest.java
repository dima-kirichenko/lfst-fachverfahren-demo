package de.lfst.demo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit-Tests fuer die LfSt-Prueflogik. Laeuft ohne Container
 * (reine Domain-Logik) in der Maven-Testphase; der CI-Build
 * schlaegt bei Rot fehl, bevor ein Image entsteht.
 */
@DisplayName("TaxNumberValidator (LfSt-Format)")
class TaxNumberValidatorTest {

    private final TaxNumberValidator validator = new TaxNumberValidator();

    @Test
    @DisplayName("gueltige bayerische Steuernummer wird akzeptiert")
    void acceptsValidBavarianTaxId() {
        assertTrue(validator.isValidFormat("91234567890"));
    }

    @ParameterizedTest(name = "ungueltig: {0}")
    @ValueSource(strings = {
            "81234567890",  // falsches Praefix (nicht Bayern)
            "9123456789",   // zu kurz (10 Stellen)
            "912345678901", // zu lang (12 Stellen)
            "9123456789A",  // Buchstabe statt Ziffer
            " 9123456789",  // zu kurz trotz Whitespace
            "9-1234567890"  // Trennzeichen unzulaessig
    })
    @DisplayName("Formatfehler werden abgelehnt")
    void rejectsMalformedTaxIds(String candidate) {
        assertFalse(validator.isValidFormat(candidate));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    @DisplayName("null/leer/blank ist ungueltig, aber kein Fehler")
    void nullAndBlankAreInvalidNotAnError(String candidate) {
        assertFalse(validator.isValidFormat(candidate));
        assertEquals("", validator.normalize(candidate == null ? null : candidate));
    }

    @Test
    @DisplayName("umgebendes Whitespace wird toleriert (Normalisierung)")
    void surroundingWhitespaceIsNormalized() {
        assertEquals("91234567890", validator.normalize("  91234567890\t"));
        assertTrue(validator.isValidFormat("  91234567890  "));
    }
}
