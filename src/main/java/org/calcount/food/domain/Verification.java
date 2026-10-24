package org.calcount.food.domain;

import jakarta.persistence.Converter;

/** How trustworthy a food record is (foods.verification). */
public enum Verification {
    VERIFIED, UNVERIFIED, CONFIRMED, DISPUTED
}

@Converter(autoApply = true)
class VerificationConverter extends LowerCaseEnumConverter<Verification> {
    VerificationConverter() {
        super(Verification.class);
    }
}
