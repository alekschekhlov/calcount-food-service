package org.calcount.food.diary;

import java.math.BigDecimal;

interface TotalsView {

    Long getEntries();

    BigDecimal getKcal();

    BigDecimal getProtein();

    BigDecimal getFat();

    BigDecimal getCarbs();
}
