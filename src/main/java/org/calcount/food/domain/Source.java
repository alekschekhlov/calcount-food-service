package org.calcount.food.domain;

import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Converter;

/**
 * Where nutrient values come from (foods.source, meal_entries.source). Constants map to lowercase
 * column values. A {@code label_photo} food must have a barcode (database CHECK).
 */
public enum Source {
    /** USDA Foundation or SR Legacy: generic foods, no barcode. */
    REFERENCE,
    /** Open Food Facts, crowdsourced. */
    OFF,
    /** USDA Branded Foods: US products with a UPC. */
    USDA_BRANDED,
    /** Entered by hand. */
    MANUAL,
    /** Estimated by Claude; a diary entry may have no food row. */
    LLM_ESTIMATE,
    /** Read by the user from a photo of the nutrition table. */
    LABEL_PHOTO;

    /** Lowercase on the wire and in the database ('usda_branded'). */
    @JsonValue
    public String wire() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}

@Converter(autoApply = true)
class SourceConverter extends LowerCaseEnumConverter<Source> {
    SourceConverter() {
        super(Source.class);
    }
}
