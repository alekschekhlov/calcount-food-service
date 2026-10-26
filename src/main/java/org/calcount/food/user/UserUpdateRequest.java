package org.calcount.food.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/** The full mutable state of a user. A null country is derived from the time zone. */
public record UserUpdateRequest(
        @Schema(description = "IANA time zone", example = "Europe/Madrid") @NotBlank String timezone,
        @Schema(description = "ru, es or en", example = "es") @NotBlank String language,
        @Schema(description = "ISO 3166-1 alpha-2 country; null derives it from the time zone", nullable = true) @Pattern(regexp = "^[A-Z]{2}$", message = "must be an ISO 3166-1 alpha-2 code such as ES") String country,
        @Schema(description = "Daily goal in kcal, above 0; null clears it", nullable = true) @Positive Integer dailyGoalKcal,
        @Schema(description = "Share label photos with Open Food Facts") @NotNull Boolean shareOff) {}
