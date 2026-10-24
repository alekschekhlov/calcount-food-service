package org.calcount.food.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class NutrientChecksTest {

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    @Test
    void roundsToOneDecimal() {
        var nutrients = NutrientChecks.valid(d("133.54"), d("1.66"), d("0.5"), d("34.25")).orElseThrow();

        assertThat(nutrients.kcal()).isEqualByComparingTo("133.5");
        assertThat(nutrients.protein()).isEqualByComparingTo("1.7");
        assertThat(nutrients.carbs()).isEqualByComparingTo("34.3");
    }

    @Test
    void acceptsTheDatabaseLimits() {
        assertThat(NutrientChecks.valid(d("900"), d("0"), d("100"), d("0"))).isPresent();
        assertThat(NutrientChecks.valid(d("0"), d("33.5"), d("33.5"), d("33.5"))).isPresent();
    }

    @Test
    void rejectsWhatTheDatabaseWouldReject() {
        assertThat(NutrientChecks.valid(d("901"), d("1"), d("1"), d("1"))).as("kcal").isEmpty();
        assertThat(NutrientChecks.valid(d("-1"), d("1"), d("1"), d("1"))).as("negative").isEmpty();
        assertThat(NutrientChecks.valid(d("100"), d("60"), d("40"), d("30"))).as("macros over 100 g").isEmpty();
        assertThat(NutrientChecks.valid(d("100"), d("101"), d("0"), d("0"))).as("one macro over 100").isEmpty();
    }

    @Test
    void missingValuesAreNotValid() {
        assertThat(NutrientChecks.valid(null, d("1"), d("1"), d("1"))).isEmpty();
        assertThat(NutrientChecks.valid(d("1"), d("1"), null, d("1"))).isEmpty();
    }
}
