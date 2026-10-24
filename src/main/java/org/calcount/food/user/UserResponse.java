package org.calcount.food.user;

import org.calcount.food.domain.AppUser;

public record UserResponse(
        long id, String timezone, String language, String country, Integer dailyGoalKcal, boolean shareOff) {

    static UserResponse of(AppUser user) {
        return new UserResponse(user.getId(), user.getTimezone(), user.getLanguage().code(), user.getCountry(),
                user.getDailyGoalKcal(), user.isShareOff());
    }
}
