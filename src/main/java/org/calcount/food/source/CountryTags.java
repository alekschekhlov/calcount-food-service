package org.calcount.food.source;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Open Food Facts country tags ("en:spain") to ISO 3166-1 alpha-2 codes. Unknown tags are skipped. */
final class CountryTags {

    private static final Map<String, String> ISO_BY_TAG = new HashMap<>();

    static {
        for (String iso : Locale.getISOCountries()) {
            ISO_BY_TAG.put(slug(Locale.of("", iso).getDisplayCountry(Locale.ENGLISH)), iso);
        }
        // Names Open Food Facts spells differently from the JDK.
        ISO_BY_TAG.put("turkey", "TR");
        ISO_BY_TAG.put("czech-republic", "CZ");
        ISO_BY_TAG.put("ivory-coast", "CI");
        ISO_BY_TAG.put("russia", "RU");
        ISO_BY_TAG.put("united-states", "US");
    }

    private CountryTags() {}

    static List<String> toIso(List<String> tags) {
        List<String> codes = new ArrayList<>();
        for (String tag : tags) {
            if (tag != null && tag.startsWith("en:")) {
                String iso = ISO_BY_TAG.get(tag.substring(3));
                if (iso != null && !codes.contains(iso)) {
                    codes.add(iso);
                }
            }
        }
        return codes;
    }

    private static String slug(String name) {
        return name.toLowerCase(Locale.ROOT).replace("&", "and").replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
    }
}
