package org.calcount.food.catalog;

import java.math.BigDecimal;

/** Projection of the native search queries; the column aliases in the SQL match these names. */
interface FoodCandidateView {

    Long getId();

    String getName();

    String getBrand();

    BigDecimal getKcal();

    BigDecimal getProtein();

    BigDecimal getFat();

    BigDecimal getCarbs();

    BigDecimal getServingG();

    String getKind();

    Integer getPieces();

    String getVerification();

    String getSource();

    String getMatchType();

    Double getScore();
}
