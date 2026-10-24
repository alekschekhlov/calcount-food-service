package org.calcount.food.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/** The full mutable state of a user. A null country is derived from the time zone. */
public record UserUpdateRequest(
        @NotBlank String timezone,
        @NotBlank String language,
        @Pattern(regexp = "^[A-Z]{2}$", message = "must be an ISO 3166-1 alpha-2 code such as ES") String country,
        @Positive Integer dailyGoalKcal,
        @NotNull Boolean shareOff) {}
