package org.calcount.food.diary;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Totals of the live (not deleted) entries of one local day. */
public record DayTotals(LocalDate date, int entries, BigDecimal kcal, BigDecimal protein, BigDecimal fat,
        BigDecimal carbs) {}
