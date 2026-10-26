package org.calcount.food.diary;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/** An absolute weight, never a delta ("+20 g"), so a repeat is harmless. */
public record EditRequest(
        @Schema(description = "Internal user id; must own the entry") @NotNull Long userId,
        @Schema(description = "New weight in g, above 0 and at most 5000", example = "180") @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("5000") BigDecimal grams) {}
