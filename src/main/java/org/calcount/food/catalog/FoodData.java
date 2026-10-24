package org.calcount.food.catalog;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.calcount.food.domain.Language;
import org.calcount.food.domain.Source;

/**
 * A shared food as an outside source describes it, ready to be cached in {@code foods}. The cache key
 * is (source, sourceRef) for generic foods and the barcode for products.
 */
public record FoodData(
        Source source, String sourceRef, String barcode, String canonicalName, String brand,
        List<LocalizedName> names, Nutrients per100g, BigDecimal servingG, List<String> countries) {

    public record LocalizedName(Language lang, String name) {}

    public FoodData withName(Language lang, String name) {
        List<LocalizedName> all = new ArrayList<>(names);
        LocalizedName extra = new LocalizedName(lang, name);
        if (!all.contains(extra)) {
            all.add(extra);
        }
        return new FoodData(source, sourceRef, barcode, canonicalName, brand, all, per100g, servingG, countries);
    }
}
