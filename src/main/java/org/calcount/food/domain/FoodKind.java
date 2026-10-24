package org.calcount.food.domain;

import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Converter;

/** A plain product or a personal recipe (foods.kind). */
public enum FoodKind {
    PRODUCT, RECIPE;

    /** Lowercase on the wire and in the database ('usda_branded'). */
    @JsonValue
    public String wire() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}

@Converter(autoApply = true)
class FoodKindConverter extends LowerCaseEnumConverter<FoodKind> {
    FoodKindConverter() {
        super(FoodKind.class);
    }
}
