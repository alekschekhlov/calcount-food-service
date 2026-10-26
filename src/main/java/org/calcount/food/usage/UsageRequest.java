package org.calcount.food.usage;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.LocalDate;

/** Tokens of one Claude call (cumulative over its tool loop); date is in the user's time zone. */
public record UsageRequest(
        @Schema(description = "Day in the user's time zone") @NotNull LocalDate date,
        @Schema(description = "Claude model id", example = "claude-sonnet-5-5") @NotBlank String model,
        @Schema(description = "Input tokens, 0 or more") @PositiveOrZero long inputTokens,
        @Schema(description = "Output tokens, 0 or more") @PositiveOrZero long outputTokens,
        @Schema(description = "Input tokens read from the prompt cache") @PositiveOrZero long cacheReadTokens,
        @Schema(description = "Input tokens written to the prompt cache") @PositiveOrZero long cacheWriteTokens) {}
