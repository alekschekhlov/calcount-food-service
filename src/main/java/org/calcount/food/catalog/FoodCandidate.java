package org.calcount.food.catalog;

import java.math.BigDecimal;

/**
 * A food the worker can pick: the name is in the user's language (else English, else the
 * canonical name). matchType is alias, fts, trigram or recent; score is null for recent.
 */
public record FoodCandidate(
        long id, String name, String brand, Nutrients per100g, BigDecimal servingG, String kind, Integer pieces,
        String verification, String source, String matchType, Double score) {

    static FoodCandidate of(FoodCandidateView view) {
        return new FoodCandidate(view.getId(), view.getName(), view.getBrand(),
                new Nutrients(view.getKcal(), view.getProtein(), view.getFat(), view.getCarbs()),
                view.getServingG(), view.getKind(), view.getPieces(), view.getVerification(), view.getSource(),
                view.getMatchType(), view.getScore());
    }
}
