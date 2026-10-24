package org.calcount.food.diary;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/** An absolute weight, never a delta ("+20 g"), so a repeat is harmless. */
public record EditRequest(
        @NotNull Long userId,
        @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("5000") BigDecimal grams) {}
