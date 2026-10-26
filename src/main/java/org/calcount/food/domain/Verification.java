package org.calcount.food.domain;

import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Converter;

/**
 * How trustworthy a food record is (foods.verification); mainly for label-photo records (spec:
 * Label photos). Unverified and disputed records are rechecked against Open Food Facts at most
 * once every 7 days, and full data there replaces them and sets {@link #VERIFIED}.
 */
public enum Verification {
    /** From a database source rather than a user's photo. The default. */
    VERIFIED,
    /** One label photo so far. */
    UNVERIFIED,
    /** Another user's photo agreed, or an admin resolved a dispute. */
    CONFIRMED,
    /** Submissions disagree; the record keeps its values until an admin resolves it. */
    DISPUTED;

    /** Lowercase on the wire and in the database ('unverified'). */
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
