package org.calcount.food.diary;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.calcount.food.domain.MealEntry;
import org.calcount.food.domain.Source;

public record EntryView(
        @Schema(description = "Entry id, what /del and /edit take") long id,
        @Schema(description = "Position within its message") int itemIndex,
        @Schema(description = "The food, null if none", nullable = true) Long foodId,
        @Schema(description = "What the user wrote") String rawText,
        @Schema(description = "Name shown to the user") String displayName,
        @Schema(description = "Weight, g") BigDecimal grams,
        @Schema(description = "Pieces, if counted", nullable = true) BigDecimal pieces,
        @Schema(description = "Energy, kcal") BigDecimal kcal,
        @Schema(description = "Protein, g") BigDecimal protein,
        @Schema(description = "Fat, g") BigDecimal fat,
        @Schema(description = "Carbohydrates, g") BigDecimal carbs,
        @Schema(description = "Where the nutrients come from") Source source,
        @Schema(description = "When it was logged (UTC)") Instant eatenAt,
        @Schema(description = "The day it counts for, in the user's time zone") LocalDate localDate) {

    static EntryView of(MealEntry e) {
        return new EntryView(e.getId(), e.getItemIndex(), e.getFoodId(), e.getRawText(), e.getDisplayName(),
                e.getGrams(), e.getPieces(), e.getKcal(), e.getProtein(), e.getFat(), e.getCarbs(), e.getSource(),
                e.getEatenAt(), e.getLocalDate());
    }
}
