package org.calcount.food.diary;

import io.swagger.v3.oas.annotations.media.Schema;

/** The changed (edited or undone) entry and the totals of its day afterwards. */
public record EntryChangeResponse(
        @Schema(description = "The entry after the change") EntryView entry,
        @Schema(description = "Totals of its day after the change") DayTotals dayTotals) {}
