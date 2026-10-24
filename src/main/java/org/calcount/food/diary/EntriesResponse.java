package org.calcount.food.diary;

import java.util.List;

public record EntriesResponse(List<EntryRef> entries, DayTotals dayTotals) {

    public record EntryRef(int itemIndex, long entryId) {}
}
