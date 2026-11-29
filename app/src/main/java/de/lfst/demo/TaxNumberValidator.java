package de.lfst.demo;

import jakarta.enterprise.context.Dependent;
import java.util.regex.Pattern;

/**
 * Prueflogik fuer bayerische Steuernummern (LfSt-Format).
 * Frameworkarme Domain-Logik (nur CDI-Scope als Marker): direkt
 * unit-testbar ohne Container und ohne JAX-RS-Runtime.
 */
@Dependent
public class TaxNumberValidator {

    /**
     * LfSt-Format: 11 Stellen, fuehrende 9 (bayerische Kennziffer).
     */
    private static final Pattern BAVARIAN_TAX_ID_PATTERN = Pattern.compile("^9[0-9]{10}$");

    /**
     * Normalisiert Roh-Input (null-sicher, Whitespace gestutzt).
     */
    public String normalize(String taxNumber) {
        return (taxNumber == null) ? "" : taxNumber.trim();
    }

    /**
     * Prueft das LfSt-Format nach Normalisierung.
     */
    public boolean isValidFormat(String taxNumber) {
        return BAVARIAN_TAX_ID_PATTERN.matcher(normalize(taxNumber)).matches();
    }
}
