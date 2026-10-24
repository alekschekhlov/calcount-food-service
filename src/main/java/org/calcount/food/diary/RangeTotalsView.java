package org.calcount.food.diary;

import java.math.BigDecimal;

interface RangeTotalsView extends TotalsView {

    /** ISO date as text: avoids driver-specific date types in projections. */
    String getDate();

    @Override
    Long getEntries();

    @Override
    BigDecimal getKcal();
}
