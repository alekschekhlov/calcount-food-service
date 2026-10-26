package org.calcount.food.diary;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import org.calcount.food.domain.Source;

/**
 * One item to log; the nutrients are already computed (per100 x grams / 100) by the caller.
 *
 * @param itemIndex position in the message; with the request id it is the idempotency key of the row
 * @param foodId the food, or null for an {@code llm_estimate} item that has no row in {@code foods}
 * @param grams eaten weight in g, above 0 and up to 5000
 * @param pieces count when logged by pieces, or null
 * @param kcal energy of this portion in kcal (not per 100 g)
 * @param protein protein of this portion in g
 * @param fat fat of this portion in g
 * @param carbs carbohydrates of this portion in g
 */
public record EntryItem(
        @Schema(description = "Position in the message, 0-based; with request_id it makes the insert idempotent") @NotNull @PositiveOrZero @Max(1000) Integer itemIndex,
        @Schema(description = "The food this item refers to, null if it matched none", nullable = true) Long foodId,
        @Schema(description = "The words the user wrote for this item", example = "steak angus 150g") @NotBlank String rawText,
        @Schema(description = "The name shown back to the user") @NotBlank String displayName,
        @Schema(description = "Weight eaten in g, above 0 and at most 5000") @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("5000") BigDecimal grams,
        @Schema(description = "Number of pieces, if the user counted pieces", nullable = true) @DecimalMin(value = "0", inclusive = false) @DecimalMax("9999.9") BigDecimal pieces,
        @Schema(description = "Where the nutrients come from") @NotNull Source source,
        @Schema(description = "Energy of this portion, kcal") @NotNull @PositiveOrZero @DecimalMax("99999.9") BigDecimal kcal,
        @Schema(description = "Protein of this portion, g") @NotNull @PositiveOrZero @DecimalMax("9999.9") BigDecimal protein,
        @Schema(description = "Fat of this portion, g") @NotNull @PositiveOrZero @DecimalMax("9999.9") BigDecimal fat,
        @Schema(description = "Carbohydrates of this portion, g") @NotNull @PositiveOrZero @DecimalMax("9999.9") BigDecimal carbs) {}
