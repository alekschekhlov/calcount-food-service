package org.calcount.food.diary;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.calcount.food.domain.MealEntry;
import org.calcount.food.domain.Source;

public record EntryView(
        long id, int itemIndex, Long foodId, String rawText, String displayName, BigDecimal grams,
        BigDecimal pieces, BigDecimal kcal, BigDecimal protein, BigDecimal fat, BigDecimal carbs, Source source,
        Instant eatenAt, LocalDate localDate) {

    static EntryView of(MealEntry e) {
        return new EntryView(e.getId(), e.getItemIndex(), e.getFoodId(), e.getRawText(), e.getDisplayName(),
                e.getGrams(), e.getPieces(), e.getKcal(), e.getProtein(), e.getFat(), e.getCarbs(), e.getSource(),
                e.getEatenAt(), e.getLocalDate());
    }
}
