package com.menzo.Product_Service.product.common;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Short upper-case codes from a name, the best first.
 *   Black -> BK, BLC, BLA, BLCK
 *   White -> WT, WHT, WHI
 *   Navy Blue -> NBE, NVB, NBL
 *   Light Blue -> LB, LBE
 *   Dark Brown -> DBN
 *   Formal Shirt -> FS, FSH, FOR
 * 2 letters first (shortest SKUs), then 3, then 4.
 * If every candidate is taken a number is appended (BK2, BK3 ...).
 */
public final class AbbreviationGenerator {

    private AbbreviationGenerator() {}


    /**
     * Provides abbreviation suggestions for given name.
     * With constraints:
     *  - max length for abbreviations
     *  - max count of abbreviations
     *  - conditions to fulfill (is taken?)
     */
    /** Up to `count` codes that are free according to `taken` (the best first), numbered variants of the best code as a last resort. */
    public static List<String> suggest(String name,
                                       int maxLen,
                                       int count,
                                       Predicate<String> taken) {
        List<String> free = new ArrayList<>();
        //  create possible abbreviation candidates
        List<String> cands = candidates(name, maxLen);
        //  approve candidates with condition and count
        for (String c : cands) {
            if (!taken.test(c) && free.size() < count) {
                free.add(c);
            }
        }
        //  add numbered suffix if count is not filled (happens if every other candidates are taken)
        String base = cands.isEmpty() ? "XX" : cands.get(0);
        for (int n = 2; free.size() < count && n < 100; n++) {
            String numbered = base.substring(0, Math.min(base.length(), maxLen - String.valueOf(n).length())) + n;
            if (!taken.test(numbered)) {
                free.add(numbered);
            }
        }
        return free;
    }


    /**
     * Generate List of various possible abbreviations for given name, within given max abbreviation length
     * (abbreviation can be chosen from the list)
     */
    static List<String> candidates(String name, int maxLen) {
        //  normalize and get every word of the name
        List<String> words = new ArrayList<>();
        for (String word : Text.normalizeKey(name).split(" ")) {
            String letters = word.toUpperCase(Locale.ROOT)
                    .replaceAll("[^A-Z0-9]", "");
            if (!letters.isEmpty()) {
                words.add(letters);
            }
        }
        Set<String> out = new LinkedHashSet<>();
        if (words.isEmpty()) {
            return List.of();
        }
        //  get last word
        String lastWord = words.get(words.size() - 1);
        //  get 1st character of the words before the last word
        StringBuilder preLastInitials = new StringBuilder();
        for (int i = 0; i < words.size() - 1; i++) {
            preLastInitials.append(words.get(i).charAt(0));
        }
        //  build abbreviations set
        if (words.size() == 1) {
            out.add(two(lastWord));
            out.add(skeleton(lastWord, 3));
            out.add(lastWord.substring(0, Math.min(3, lastWord.length())));
            out.add(skeleton(lastWord, 4));
            out.add(lastWord.substring(0, Math.min(4, lastWord.length())));
        } else {
            StringBuilder all = new StringBuilder(preLastInitials)
                    .append(lastWord.charAt(0));
            out.add(all.toString());                                              // Light Blue -> LB
            out.add(preLastInitials + two(lastWord));                                  // Dark Brown -> DBN
            out.add(preLastInitials + skeleton(lastWord, 3));
            String joined = String.join("", words);
            out.add(skeleton(joined, 3));
            out.add(skeleton(joined, 4));
        }
        List<String> result = new ArrayList<>();
        for (String c : out) {
            if (c.length() >= 2 && c.length() <= maxLen) {
                result.add(c);
            }
        }
        return result;
    }


    //  -------------------------------------------------------- helpers

    /**
     * find if given character is vowel or not
     */
    private static boolean isVowel(char c) {
        return "AEIOU".indexOf(c) >= 0;
    }


    /**
     * Generate 2-character abbreviation from a word
     * 1st character + last consonant (non-vowel character)
     * eg: BLACK -> BK
     */
    private static String two(String word) {
        if (word.length() == 1) {
            return word + word;
        }
        for (int i = word.length() - 1; i >= 1; i--) {
            if (!isVowel(word.charAt(i))) {
                return "" + word.charAt(0) + word.charAt(i);
            }
        }
        return word.substring(0, 2);
    }


    /**
     * Generate consonant skeleton: abbreviation from a word with given length
     * 1st character + following consonants (padded with the remaining letters, until given length)
     * eg: BLACK -> BLC (for length 3)
     */
    private static String skeleton(String word, int len) {
        //  adding 1st character anyway
        StringBuilder sb = new StringBuilder()
                .append(word.charAt(0));
        //  append remaining consonants - until given abbr length
        for (int i = 1; i < word.length() && sb.length() < len; i++) {
            if (!isVowel(word.charAt(i))) {
                sb.append(word.charAt(i));
            }
        }
        //  append vowels if not enough consonants are available - until given abbr length
        for (int i = 1; i < word.length() && sb.length() < len; i++) {
            if (isVowel(word.charAt(i))) {
                sb.append(word.charAt(i));
            }
        }
        return sb.toString();
    }
}
