package org.calcount.food.source;

import java.math.BigDecimal;
import tools.jackson.databind.JsonNode;

/** Outside APIs return numbers as numbers or as strings, and leave fields out: read both leniently. */
final class JsonValues {

    private JsonValues() {}

    static BigDecimal decimal(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return node.decimalValue();
        }
        try {
            return new BigDecimal(node.asString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static String text(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        String text = node.asString().trim();
        return text.isEmpty() ? null : text;
    }
}
