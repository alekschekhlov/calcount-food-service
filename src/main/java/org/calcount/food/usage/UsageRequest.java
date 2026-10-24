package org.calcount.food.usage;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.LocalDate;

/** Tokens of one Claude call (cumulative over its tool loop); date is in the user's time zone. */
public record UsageRequest(
        @NotNull LocalDate date,
        @NotBlank String model,
        @PositiveOrZero long inputTokens,
        @PositiveOrZero long outputTokens,
        @PositiveOrZero long cacheReadTokens,
        @PositiveOrZero long cacheWriteTokens) {}
