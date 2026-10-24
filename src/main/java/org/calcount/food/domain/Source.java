package org.calcount.food.domain;

import jakarta.persistence.Converter;

/** Where nutrient values come from (foods.source, meal_entries.source). */
public enum Source {
    REFERENCE, OFF, USDA_BRANDED, MANUAL, LLM_ESTIMATE, LABEL_PHOTO
}

@Converter(autoApply = true)
class SourceConverter extends LowerCaseEnumConverter<Source> {
    SourceConverter() {
        super(Source.class);
    }
}
