package com.yokaiworks.kon_backend.common;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * URL-friendly slug üretici.
 * "Favori Animelerim!" → "favori-animelerim"
 */
public final class SlugUtils {

    private SlugUtils() {}

    private static final Pattern NON_ASCII   = Pattern.compile("[^\\p{ASCII}]");
    private static final Pattern NON_ALNUM   = Pattern.compile("[^a-z0-9\\s-]");
    private static final Pattern WHITESPACE  = Pattern.compile("[\\s]+");
    private static final Pattern MULTI_DASH  = Pattern.compile("-{2,}");

    public static String toSlug(String input) {
        if (input == null || input.isBlank()) return "list";

        String slug = input.toLowerCase();

        // Unicode karakterleri normalize et (é → e gibi)
        slug = Normalizer.normalize(slug, Normalizer.Form.NFD);
        slug = NON_ASCII.matcher(slug).replaceAll("");

        // Harf ve rakam dışındakileri kaldır
        slug = NON_ALNUM.matcher(slug).replaceAll(" ");

        // Boşlukları tire yap
        slug = WHITESPACE.matcher(slug.trim()).replaceAll("-");

        // Çift tireleri tek yap
        slug = MULTI_DASH.matcher(slug).replaceAll("-");

        // Max 100 karakter
        if (slug.length() > 100) slug = slug.substring(0, 100);

        // Sonda tire varsa kaldır
        slug = slug.replaceAll("-$", "");

        return slug.isBlank() ? "list" : slug;
    }
}