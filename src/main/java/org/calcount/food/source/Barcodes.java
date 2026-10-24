package org.calcount.food.source;

import java.util.Optional;
import java.util.regex.Pattern;

final class Barcodes {

    private static final Pattern DIGITS = Pattern.compile("^[0-9]{8,14}$");
    private static final int UPC_LENGTH = 12;

    private Barcodes() {}

    /**
     * A UPC (12 digits) and the EAN-13 with a leading zero are the same code, and so is a GTIN-14
     * padded with zeros: strip leading zeros down to 12 digits so a product has one key. Anything
     * that is not 8 to 14 digits is not a barcode.
     */
    static Optional<String> normalize(String code) {
        if (code == null || !DIGITS.matcher(code).matches()) {
            return Optional.empty();
        }
        String normalized = code;
        while (normalized.length() > UPC_LENGTH && normalized.startsWith("0")) {
            normalized = normalized.substring(1);
        }
        return Optional.of(normalized);
    }
}
