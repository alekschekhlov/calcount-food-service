package org.calcount.food.user;

import io.swagger.v3.oas.annotations.media.Schema;
import org.calcount.food.domain.AppUser;

public record UserResponse(
        @Schema(description = "Internal user id") long id,
        @Schema(description = "IANA time zone", example = "Europe/Madrid") String timezone,
        @Schema(description = "ru, es or en", example = "es") String language,
        @Schema(description = "ISO 3166-1 alpha-2 country", example = "ES") String country,
        @Schema(description = "Daily goal in kcal, null if not set", nullable = true) Integer dailyGoalKcal,
        @Schema(description = "Whether label photos may be shared with Open Food Facts") boolean shareOff) {

    static UserResponse of(AppUser user) {
        return new UserResponse(user.getId(), user.getTimezone(), user.getLanguage().code(), user.getCountry(),
                user.getDailyGoalKcal(), user.isShareOff());
    }
}
