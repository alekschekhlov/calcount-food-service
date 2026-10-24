package org.calcount.food.source;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import org.calcount.food.catalog.Nutrients;

/**
 * The same checks as the CHECK constraints of {@code foods}. Outside data that fails them counts as
 * "not found" and is never saved.
 */
final class NutrientChecks {

    private static final BigDecimal MAX_KCAL = new BigDecimal("900");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal MACRO_TOLERANCE = new BigDecimal("100.5");

    private NutrientChecks() {}

    static Optional<Nutrients> valid(BigDecimal kcal, BigDecimal protein, BigDecimal fat, BigDecimal carbs) {
        if (kcal == null || protein == null || fat == null || carbs == null) {
            return Optional.empty();
        }
        BigDecimal k = round(kcal);
        BigDecimal p = round(protein);
        BigDecimal f = round(fat);
        BigDecimal c = round(carbs);
        boolean ok = k.signum() >= 0 && k.compareTo(MAX_KCAL) <= 0
                && inRange(p) && inRange(f) && inRange(c)
                && p.add(f).add(c).compareTo(MACRO_TOLERANCE) <= 0;
        return ok ? Optional.of(new Nutrients(k, p, f, c)) : Optional.empty();
    }

    private static boolean inRange(BigDecimal macro) {
        return macro.signum() >= 0 && macro.compareTo(HUNDRED) <= 0;
    }

    private static BigDecimal round(BigDecimal value) {
        return value.setScale(1, RoundingMode.HALF_UP);
    }
}
