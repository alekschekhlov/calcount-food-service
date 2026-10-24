package org.calcount.food.diary;

import java.time.LocalDate;
import java.util.List;

public record DayResponse(LocalDate date, List<EntryView> entries, DayTotals totals) {}
