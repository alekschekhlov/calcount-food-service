package org.calcount.food.source;

import java.util.List;
import java.util.Optional;
import org.calcount.food.catalog.FoodData;
import org.springframework.stereotype.Component;

/**
 * The barcode fallback built from users' photos of the nutrition table. Those records are shared
 * foods, so the {@code local} step already finds them; this source has nothing to fetch. It exists so
 * the chain can name it, and ends the chain with "not found", which makes the worker ask for a photo.
 */
@Component
class LabelPhotoSource implements FoodSource {

    @Override
    public String id() {
        return "label-photo";
    }

    @Override
    public Optional<FoodData> byBarcode(String code, UserLocale locale) {
        return Optional.empty();
    }

    @Override
    public List<FoodData> search(String query, UserLocale locale) {
        return List.of();
    }
}
