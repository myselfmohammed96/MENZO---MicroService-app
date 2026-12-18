package com.menzo.Product_Service.product.common;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Super-SKU suggestions: SHORT, readable, always ending with the colour code:
 *   FSH7-BK, FSH-OX-BK, FSH-FS-BK, FSH-OXFS-BK ... (formal shirt, "Oxford", full sleeve, black)
 * A size SKU is superSku + "-" + size code (FSH7-BK-XL).
 */
public final class SkuSuggester {

    public static final int MAX_SUPER_SKU = 24;
    private static final Set<String> STOP = Set.of("AND", "FOR", "THE", "OF", "WITH", "A", "IN");

    private SkuSuggester() {
    }

    public static boolean validSuperSku(String s) {
        return s != null && s.length() >= 3 && s.length() <= MAX_SUPER_SKU && s.matches("^[A-Z0-9]+(-[A-Z0-9]+)+$");
    }

    public static List<String> suggest(String categoryAbbr, String subAbbr, String productName, List<String> attributeCodes,
                                       long nextSequence, String colorCode, int count, Predicate<String> taken) {
        String initials = nameInitials(productName);
        String attrs = String.join("", attributeCodes == null ? List.<String>of() : attributeCodes);
        String sub = subAbbr == null ? "" : subAbbr;
        String cat = categoryAbbr == null ? "" : categoryAbbr;
        List<String> stems = new ArrayList<>();
        stems.add(sub + nextSequence);                                  // FSH7
        if (!initials.isEmpty()) {
            stems.add(sub + "-" + initials);                            // FSH-OX
        }
        if (!attrs.isEmpty()) {
            stems.add(sub + "-" + attrs);                               // FSH-FS
            if (!initials.isEmpty()) {
                stems.add(sub + "-" + initials + attrs);                // FSH-OXFS
            }
        }
        stems.add(cat + sub + nextSequence);                            // SHFSH7
        if (!initials.isEmpty()) {
            stems.add(initials + "-" + sub + nextSequence);             // OX-FSH7
        }
        Set<String> out = new LinkedHashSet<>();
        stems.stream().map(s -> (s + "-" + colorCode).toUpperCase(Locale.ROOT))
                .filter(SkuSuggester::validSuperSku)
                .sorted((a, b) -> Integer.compare(a.length(), b.length()))
                .forEach(out::add);
        List<String> free = new ArrayList<>();
        for (String s : out) {
            if (!taken.test(s) && free.size() < count) {
                free.add(s);
            }
        }
        for (int n = 1; free.size() < count && n < 200; n++) {          // never run dry: bump the sequence
            String s = (sub + (nextSequence + n) + "-" + colorCode).toUpperCase(Locale.ROOT);
            if (validSuperSku(s) && !taken.test(s)) {
                free.add(s);
            }
        }
        return free;
    }

    private static String nameInitials(String name) {
        if (name == null) {
            return "";
        }
        List<String> words = new ArrayList<>();
        for (String w : Text.normalizeKey(name).toUpperCase(Locale.ROOT).split(" ")) {
            String l = w.replaceAll("[^A-Z0-9]", "");
            if (!l.isEmpty() && !STOP.contains(l)) {
                words.add(l);
            }
        }
        if (words.isEmpty()) {
            return "";
        }
        if (words.size() == 1) {
            List<String> c = AbbreviationGenerator.candidates(words.get(0), 3);
            return c.isEmpty() ? "" : c.get(0);
        }
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (sb.length() < 3) {
                sb.append(w.charAt(0));
            }
        }
        return sb.toString();
    }
}
