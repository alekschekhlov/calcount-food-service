package org.calcount.food.source;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.calcount.food.catalog.FoodData;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** USDA Foundation and SR Legacy (public domain): generic foods by their English name. */
@Component
class UsdaReferenceSource implements FoodSource {

    private static final int PAGE_SIZE = 5;

    private final UsdaClient usda;

    UsdaReferenceSource(UsdaClient usda) {
        this.usda = usda;
    }

    @Override
    public String id() {
        return "usda";
    }

    @Override
    public Optional<FoodData> byBarcode(String code, UserLocale locale) {
        return Optional.empty();
    }

    @Override
    public List<FoodData> search(String query, UserLocale locale) {
        if (!usda.configured()) {
            return List.of();
        }
        List<FoodData> foods = new ArrayList<>();
        for (JsonNode food : usda.search(query, "Foundation,SR Legacy", PAGE_SIZE)) {
            UsdaMapper.reference(food).ifPresent(foods::add);
        }
        return foods;
    }
}
