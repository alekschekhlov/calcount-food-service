package org.calcount.food.domain;

import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Converter;

/** How trustworthy a food record is (foods.verification). */
public enum Verification {
    VERIFIED, UNVERIFIED, CONFIRMED, DISPUTED;

    /** Lowercase on the wire and in the database ('usda_branded'). */
    @JsonValue
    public String wire() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}

@Converter(autoApply = true)
class VerificationConverter extends LowerCaseEnumConverter<Verification> {
    VerificationConverter() {
        super(Verification.class);
    }
}
