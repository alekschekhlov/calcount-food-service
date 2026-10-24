package org.calcount.food.domain;

import jakarta.persistence.Converter;

/** A plain product or a personal recipe (foods.kind). */
public enum FoodKind {
    PRODUCT, RECIPE
}

@Converter(autoApply = true)
class FoodKindConverter extends LowerCaseEnumConverter<FoodKind> {
    FoodKindConverter() {
        super(FoodKind.class);
    }
}
