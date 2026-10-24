package org.calcount.food.source;

import java.util.List;
import java.util.Optional;
import org.calcount.food.catalog.FoodData;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * USDA Branded: only helps with US products, so it sits in the US chain. The search takes the UPC as
 * the query and may return near matches: only an exact normalized {@code gtinUpc} match counts.
 */
@Component
class UsdaBrandedSource implements FoodSource {

    private static final int PAGE_SIZE = 10;

    private final UsdaClient usda;

    UsdaBrandedSource(UsdaClient usda) {
        this.usda = usda;
    }

    @Override
    public String id() {
        return "usda-branded";
    }

    @Override
    public Optional<FoodData> byBarcode(String code, UserLocale locale) {
        if (!usda.configured()) {
            return Optional.empty();
        }
        for (JsonNode food : usda.search(code, "Branded", PAGE_SIZE)) {
            Optional<FoodData> mapped = UsdaMapper.branded(food);
            if (mapped.isPresent() && code.equals(mapped.get().barcode())) {
                return mapped;
            }
        }
        return Optional.empty();
    }

    @Override
    public List<FoodData> search(String query, UserLocale locale) {
        return List.of();
    }
}
