package org.calcount.food.source;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.calcount.food.catalog.FoodData;
import org.calcount.food.catalog.FoodData.LocalizedName;
import org.calcount.food.catalog.Nutrients;
import org.calcount.food.domain.Language;
import org.calcount.food.domain.Source;
import tools.jackson.databind.JsonNode;

/** Maps an Open Food Facts API v2 product response to {@link FoodData}. */
final class OffProductMapper {

    private static final BigDecimal KJ_PER_KCAL = new BigDecimal("4.184");
    private static final BigDecimal MAX_SERVING_G = new BigDecimal("5000");

    private OffProductMapper() {}

    static Optional<FoodData> map(JsonNode response, String barcode, UserLocale locale) {
        JsonNode product = response.path("product");
        if (response.path("status").asInt(0) != 1 || product.isMissingNode() || !product.isObject()) {
            return Optional.empty();
        }
        List<LocalizedName> names = names(product, locale);
        String canonical = canonicalName(product, names);
        if (canonical == null) {
            return Optional.empty();
        }
        return nutrients(product.path("nutriments")).map(nutrients -> new FoodData(
                Source.OFF, barcode, barcode, canonical, brand(product), names, nutrients, serving(product),
                countries(product)));
    }

    private static List<LocalizedName> names(JsonNode product, UserLocale locale) {
        List<LocalizedName> names = new ArrayList<>();
        for (Language lang : Language.values()) {
            String name = JsonValues.text(product.path("product_name_" + lang.code()));
            if (name != null) {
                names.add(new LocalizedName(lang, name));
            }
        }
        // product_name is in the product's own language; an unsupported one goes under the user's.
        String generic = JsonValues.text(product.path("product_name"));
        if (generic != null) {
            Language own = Language.parse(JsonValues.text(product.path("lang")))
                    .or(() -> Language.parse(locale.language())).orElse(Language.EN);
            if (names.stream().noneMatch(n -> n.lang() == own)) {
                names.add(new LocalizedName(own, generic));
            }
        }
        return names;
    }

    private static String canonicalName(JsonNode product, List<LocalizedName> names) {
        String english = JsonValues.text(product.path("product_name_en"));
        if (english != null) {
            return english;
        }
        String generic = JsonValues.text(product.path("product_name"));
        if (generic != null) {
            return generic;
        }
        return names.isEmpty() ? null : names.get(0).name();
    }

    private static Optional<Nutrients> nutrients(JsonNode n) {
        BigDecimal kcal = JsonValues.decimal(n.path("energy-kcal_100g"));
        if (kcal == null) {
            BigDecimal kj = JsonValues.decimal(n.path("energy_100g"));
            kcal = kj == null ? null : kj.divide(KJ_PER_KCAL, 4, RoundingMode.HALF_UP);
        }
        return NutrientChecks.valid(kcal, JsonValues.decimal(n.path("proteins_100g")),
                JsonValues.decimal(n.path("fat_100g")), JsonValues.decimal(n.path("carbohydrates_100g")));
    }

    private static String brand(JsonNode product) {
        String brands = JsonValues.text(product.path("brands"));
        return brands == null ? null : brands.split(",")[0].trim();
    }

    private static BigDecimal serving(JsonNode product) {
        BigDecimal serving = JsonValues.decimal(product.path("serving_quantity"));
        boolean usable = serving != null && serving.signum() > 0 && serving.compareTo(MAX_SERVING_G) <= 0;
        return usable ? serving.setScale(1, RoundingMode.HALF_UP) : null;
    }

    private static List<String> countries(JsonNode product) {
        List<String> tags = new ArrayList<>();
        product.path("countries_tags").forEach(tag -> tags.add(tag.asString()));
        return CountryTags.toIso(tags);
    }
}
