package org.calcount.food.diary;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record EntriesResponse(
        @Schema(description = "One reference per item, in the order sent") List<EntryRef> entries,
        @Schema(description = "Totals of the day of the new entries") DayTotals dayTotals) {

    public record EntryRef(
            @Schema(description = "Index of the item in the request") int itemIndex,
            @Schema(description = "Id of the entry created for it") long entryId) {}
}
