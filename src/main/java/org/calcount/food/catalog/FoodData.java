package org.calcount.food.catalog;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.calcount.food.domain.Language;
import org.calcount.food.domain.Source;

/**
 * A shared food as an outside source describes it, ready to be cached in {@code foods}. The cache key
 * is (source, sourceRef) for generic foods and the barcode for products.
 *
 * @param sourceRef id in the source (OFF code, USDA fdcId); null for sources without one
 * @param barcode normalized barcode, or null for a generic food
 * @param canonicalName internal name; display names are in {@code names}
 * @param brand first brand, or null
 * @param per100g nutrients per 100 g, already validated by {@code NutrientChecks}
 * @param servingG typical portion in grams, or null when unknown
 * @param countries ISO 3166-1 alpha-2 codes of the countries where it is sold, empty when unknown
 */
public record FoodData(
        Source source, String sourceRef, String barcode, String canonicalName, String brand,
        List<LocalizedName> names, Nutrients per100g, BigDecimal servingG, List<String> countries) {

    /** One row of {@code food_names}: a display name in one language. */
    public record LocalizedName(Language lang, String name) {}

    /** A copy with one more name; nothing changes when that exact (lang, name) is already there. */
    public FoodData withName(Language lang, String name) {
        List<LocalizedName> all = new ArrayList<>(names);
        LocalizedName extra = new LocalizedName(lang, name);
        if (!all.contains(extra)) {
            all.add(extra);
        }
        return new FoodData(source, sourceRef, barcode, canonicalName, brand, all, per100g, servingG, countries);
    }
}
