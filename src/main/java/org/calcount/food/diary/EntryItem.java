package org.calcount.food.diary;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import org.calcount.food.domain.Source;

/** One item to log; the nutrients are already computed (per100 x grams / 100) by the caller. */
public record EntryItem(
        @NotNull @PositiveOrZero @Max(1000) Integer itemIndex,
        Long foodId,
        @NotBlank String rawText,
        @NotBlank String displayName,
        @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("5000") BigDecimal grams,
        @DecimalMin(value = "0", inclusive = false) @DecimalMax("9999.9") BigDecimal pieces,
        @NotNull Source source,
        @NotNull @PositiveOrZero @DecimalMax("99999.9") BigDecimal kcal,
        @NotNull @PositiveOrZero @DecimalMax("9999.9") BigDecimal protein,
        @NotNull @PositiveOrZero @DecimalMax("9999.9") BigDecimal fat,
        @NotNull @PositiveOrZero @DecimalMax("9999.9") BigDecimal carbs) {}
