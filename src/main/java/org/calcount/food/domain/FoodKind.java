package org.calcount.food.domain;

import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Converter;

/**
 * Kind of a {@code foods} row (foods.kind). A recipe is always personal (has an owner) and carries
 * cooked weight and pieces; a recipe is never an ingredient of another recipe (checked in the
 * service, a CHECK cannot see other rows).
 */
public enum FoodKind {
    /** A product or generic food, shared or personal. */
    PRODUCT,
    /** A personal recipe made of products. */
    RECIPE;

    /** Lowercase on the wire and in the database ('product'). */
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
