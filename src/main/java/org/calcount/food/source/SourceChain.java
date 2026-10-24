package org.calcount.food.source;

import java.util.List;

/** Which sources to try, in order, for a barcode and for a generic (reference) food. */
public record SourceChain(List<String> barcode, List<String> reference) {

    public SourceChain {
        barcode = ids(barcode);
        reference = ids(reference);
    }

    /**
     * YAML 1.1 reads an unquoted {@code off} as the boolean false, which is how the Open Food Facts id
     * arrives from a hand-written ConfigMap. Read it back as "off" instead of silently skipping the source.
     */
    private static List<String> ids(List<String> ids) {
        return ids == null ? List.of() : ids.stream().map(id -> "false".equals(id) ? "off" : id).toList();
    }
}
