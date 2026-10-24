package org.calcount.food.source;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import org.calcount.food.catalog.FoodData;
import org.calcount.food.catalog.FoodData.LocalizedName;
import org.calcount.food.catalog.Nutrients;
import org.calcount.food.domain.Language;
import org.calcount.food.domain.Source;
import tools.jackson.databind.JsonNode;

/** Maps USDA FoodData Central search results (values per 100 g) to {@link FoodData}. */
final class UsdaMapper {

    private static final int PROTEIN = 1003;
    private static final int FAT = 1004;
    private static final int CARBS = 1005;
    private static final int ENERGY_KCAL = 1008;
    private static final int ENERGY_KJ = 1062;
    private static final int ENERGY_ATWATER_GENERAL = 2047;
    private static final int ENERGY_ATWATER_SPECIFIC = 2048;
    private static final BigDecimal KJ_PER_KCAL = new BigDecimal("4.184");
    private static final BigDecimal MAX_SERVING_G = new BigDecimal("5000");

    private UsdaMapper() {}

    /** A Foundation or SR Legacy food: generic, named in English, no barcode. */
    static Optional<FoodData> reference(JsonNode food) {
        String description = JsonValues.text(food.path("description"));
        String id = JsonValues.text(food.path("fdcId"));
        if (description == null || id == null) {
            return Optional.empty();
        }
        return nutrients(food.path("foodNutrients")).map(nutrients -> new FoodData(
                Source.REFERENCE, id, null, description, null,
                List.of(new LocalizedName(Language.EN, description)), nutrients, null, List.of()));
    }

    /** A branded product with a UPC/EAN; the caller still has to check that the code matches. */
    static Optional<FoodData> branded(JsonNode food) {
        String description = JsonValues.text(food.path("description"));
        String id = JsonValues.text(food.path("fdcId"));
        Optional<String> barcode = Barcodes.normalize(JsonValues.text(food.path("gtinUpc")));
        if (description == null || id == null || barcode.isEmpty()) {
            return Optional.empty();
        }
        String brand = JsonValues.text(food.path("brandName"));
        if (brand == null) {
            brand = JsonValues.text(food.path("brandOwner"));
        }
        String finalBrand = brand;
        return nutrients(food.path("foodNutrients")).map(nutrients -> new FoodData(
                Source.USDA_BRANDED, id, barcode.get(), description, finalBrand,
                List.of(new LocalizedName(Language.EN, description)), nutrients, serving(food), List.of()));
    }

    private static Optional<Nutrients> nutrients(JsonNode list) {
        BigDecimal kcal = energy(list);
        return NutrientChecks.valid(kcal, value(list, PROTEIN, "G"), value(list, FAT, "G"), value(list, CARBS, "G"));
    }

    private static BigDecimal energy(JsonNode list) {
        for (int id : new int[] {ENERGY_KCAL, ENERGY_ATWATER_GENERAL, ENERGY_ATWATER_SPECIFIC}) {
            BigDecimal kcal = value(list, id, "KCAL");
            if (kcal != null) {
                return kcal;
            }
        }
        BigDecimal kj = value(list, ENERGY_KJ, "KJ");
        return kj == null ? null : kj.divide(KJ_PER_KCAL, 4, RoundingMode.HALF_UP);
    }

    private static BigDecimal value(JsonNode list, int nutrientId, String unit) {
        for (JsonNode nutrient : list) {
            if (nutrient.path("nutrientId").asInt(-1) == nutrientId
                    && unit.equalsIgnoreCase(JsonValues.text(nutrient.path("unitName")))) {
                return JsonValues.decimal(nutrient.path("value"));
            }
        }
        return null;
    }

    private static BigDecimal serving(JsonNode food) {
        BigDecimal size = JsonValues.decimal(food.path("servingSize"));
        boolean grams = "g".equalsIgnoreCase(JsonValues.text(food.path("servingSizeUnit")));
        boolean usable = grams && size != null && size.signum() > 0 && size.compareTo(MAX_SERVING_G) <= 0;
        return usable ? size.setScale(1, RoundingMode.HALF_UP) : null;
    }
}
