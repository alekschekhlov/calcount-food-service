package org.calcount.food.diary;

/** The changed (edited or undone) entry and the totals of its day afterwards. */
public record EntryChangeResponse(EntryView entry, DayTotals dayTotals) {}
