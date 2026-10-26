package org.calcount.food.diary;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Totals of the live (not deleted) entries of one local day. */
public record DayTotals(
        @Schema(description = "The local day") LocalDate date,
        @Schema(description = "Number of live entries") int entries,
        @Schema(description = "Energy, kcal") BigDecimal kcal,
        @Schema(description = "Protein, g") BigDecimal protein,
        @Schema(description = "Fat, g") BigDecimal fat,
        @Schema(description = "Carbohydrates, g") BigDecimal carbs) {}
