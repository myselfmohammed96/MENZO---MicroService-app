package com.menzo.Product_Service.product.common;

import com.menzo.Product_Service.global.exception.CatalogException;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

public final class Validators {

    private static final Pattern NAME = Pattern.compile("^[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N} &'’./()+-]*$");
    private static final Pattern ABBR = Pattern.compile("^[A-Z0-9]{2,6}$");

    private Validators() {}


    /**
     * Name - cleaned, normalized (length & character)
     * throws a field error if fails
     */
    public static String name(String field,
                              String label,
                              String rawValue,
                              int min,
                              int max) {
        String value = Text.clean(rawValue);
        if (value == null || value.isEmpty()) {
            throw CatalogException.invalid(field, label + " is required.");
        }
        if (value.length() < min || value.length() > max) {
            throw CatalogException.invalid(field, label + " must be " + min + "-" + max + " characters.");
        }
        if (!NAME.matcher(value).matches()) {
            throw CatalogException.invalid(field, label + " contains invalid characters.");
        }
        return value;
    }


    /**
     * Abbreviation - cleaned & normalized
     * null/blank - returns null
     */
    public static String abbreviation(String field,
                                      String rawValue) {
        String value = Text.clean(rawValue);
        if (value == null || value.isEmpty()) {
            return null;
        }
        value = value.toUpperCase(Locale.ROOT);
        if (!ABBR.matcher(value).matches()) {
            throw CatalogException.invalid(field, "Abbreviation must be 2-6 letters or digits.");
        }
        return value;
    }


    /**
     *
     */
    public static String optionalText(String field, String label, String raw, int max) {
        String v = Text.clean(raw);
        if (v == null || v.isEmpty()) {
            return null;
        }
        if (v.length() > max) {
            throw CatalogException.invalid(field, label + " must be at most " + max + " characters.");
        }
        return v;
    }


    /**
     *
     */
    public static BigDecimal money(String field, BigDecimal v, boolean required) {
        if (v == null) {
            if (required) {
                throw CatalogException.invalid(field, "Required.");
            }
            return null;
        }
        if (v.signum() <= 0 || v.compareTo(new BigDecimal("10000000")) > 0 || v.scale() > 2) {
            throw CatalogException.invalid(field, "Must be greater than 0, at most 10,000,000, with at most 2 decimals.");
        }
        return v.setScale(2, java.math.RoundingMode.UNNECESSARY);
    }
}
