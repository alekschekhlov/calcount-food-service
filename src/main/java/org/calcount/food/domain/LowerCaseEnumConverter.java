package org.calcount.food.domain;

import jakarta.persistence.AttributeConverter;
import java.util.Locale;

/**
 * Maps an enum to the lowercase text the CHECK constraints expect ('reference', not 'REFERENCE').
 * Plain @Enumerated(EnumType.STRING) would write the constant name and violate the constraints.
 */
abstract class LowerCaseEnumConverter<E extends Enum<E>> implements AttributeConverter<E, String> {

    private final Class<E> type;

    LowerCaseEnumConverter(Class<E> type) {
        this.type = type;
    }

    @Override
    public String convertToDatabaseColumn(E value) {
        return value == null ? null : value.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public E convertToEntityAttribute(String value) {
        return value == null ? null : Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
    }
}
