package com.eventsphere.eventsphere.common.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Generates clean, lowercase URL-safe slugs from human-readable titles and names.
 */
public final class SlugUtils {

    private static final Pattern NON_LATIN = Pattern.compile("[^\\w-]");
    private static final Pattern WHITESPACE = Pattern.compile("[\\s_]+");
    private static final Pattern MULTI_DASH = Pattern.compile("-{2,}");

    private SlugUtils() {
    }

    public static String toSlug(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String normalized = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        String replaced = WHITESPACE.matcher(normalized).replaceAll("-");
        String cleaned = NON_LATIN.matcher(replaced).replaceAll("");
        String collapsed = MULTI_DASH.matcher(cleaned).replaceAll("-");
        return collapsed.replaceAll("^-|-$", "").toLowerCase(Locale.ROOT);
    }
}
