package org.calcount.food.domain;

import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Converter;

/** Where nutrient values come from (foods.source, meal_entries.source). */
public enum Source {
    REFERENCE, OFF, USDA_BRANDED, MANUAL, LLM_ESTIMATE, LABEL_PHOTO;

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
