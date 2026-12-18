package com.menzo.Product_Service.product.common;

import com.menzo.Product_Service.global.exception.CatalogException;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.HexFormat;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;

public final class Text {

    private static final Pattern ZERO_WIDTH = Pattern.compile("[\\u200B-\\u200D\\u2060\\uFEFF]");
    private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}");
    private static final Pattern WS = Pattern.compile("\\s+");
    private static final SecureRandom RANDOM = new SecureRandom();

    private Text() {
    }


    /**
     * Converts string -> bytes -> sha-256 hash -> hexadecimal string
     * used to create fixed length, consistent fingerprint of the original string
     */
    public static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }


    /**
     * Formats multi-line string (plain-text description)
     * tags and control characters removed, line breaks kept.
     */
    public static String plainMultiline(String value, int max) {
        if (value == null) {
            return null;
        }
        String s = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .replace("\r\n", "\n")
                .replace('\r', '\n');
        s = ZERO_WIDTH.matcher(s)
                .replaceAll("");
        s = s.replaceAll("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]", "");
        s = s.replaceAll("<[^>]{0,200}>", "").strip();
        if (s.isEmpty()) {
            return null;
        }
        if (s.length() > max) {
            throw CatalogException.invalid("description", "Description must be at most " + max + " characters.");
        }
        return s;
    }


    /**
     * Cleans string with invisible Unicode characters (zero-width, control characters & white spaces)
     */
    public static String clean(String value) {
        if (value == null) {
            return null;
        }
        String s = Normalizer.normalize(value, Normalizer.Form.NFKC);
        s = ZERO_WIDTH.matcher(s).replaceAll("");
        s = CONTROL.matcher(s).replaceAll(" ");
        return WS.matcher(s).replaceAll(" ").strip();
    }


    /**
     * Normalizes a string to create a clean, consistent search/comparison key
     * Identity form checks: "T-Shirt", "t shirt" and "T SHIRT" share one key.
     * Accents are dropped from Latin letters only.
     */
    public static String normalizeKey(String value) {
        if (value == null) {
            return "";
        }
        String s = Normalizer.normalize(value, Normalizer.Form.NFKD)
                .replaceAll("(?<=\\p{IsLatin})\\p{M}+", "");
        s = Normalizer.normalize(s, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT);
        return s.replaceAll("[^\\p{L}\\p{M}\\p{N}]+", " ").strip();
    }


    /**
     * Escapes special characters used in SQL LIKE patterns (%, _, newLine character in java)
     */
    public static String likeEscape(String s) {
        return s.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }


    /**
     * Generates a random positive long number (greater than zero)
     * used to store in delete_token when a row is soft-deleted, so the name can be used again by new live row.
     */
    public static long newDeleteToken() {
        long token;
        do {
            token = RANDOM.nextLong() & Long.MAX_VALUE;
        } while (token == 0);
        return token;
    }
}
