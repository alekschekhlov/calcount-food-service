package org.calcount.food.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/** Nutrients per 100 g: kcal in kilocalories, protein, fat and carbs in grams, one decimal. */
public record Nutrients(
        @Schema(description = "Energy, kcal") BigDecimal kcal,
        @Schema(description = "Protein, g") BigDecimal protein,
        @Schema(description = "Fat, g") BigDecimal fat,
        @Schema(description = "Carbohydrates, g") BigDecimal carbs) {}
