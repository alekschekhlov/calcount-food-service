package org.calcount.food.catalog;

import java.math.BigDecimal;

/** Nutrients per 100 g. */
public record Nutrients(BigDecimal kcal, BigDecimal protein, BigDecimal fat, BigDecimal carbs) {}
