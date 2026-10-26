package org.calcount.food.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/**
 * A food the worker can pick: the name is in the user's language (else English, else the
 * canonical name). matchType is alias, fts, trigram or recent; score is null for recent.
 */
public record FoodCandidate(
        @Schema(description = "Food id") long id,
        @Schema(description = "Name in the requested language, else English, else canonical") String name,
        @Schema(description = "Brand, null for generic foods", nullable = true) String brand,
        @Schema(description = "Nutrients per 100 g") Nutrients per100g,
        @Schema(description = "Size of one serving in g, null if unknown", nullable = true) BigDecimal servingG,
        @Schema(description = "Kind of food", example = "product") String kind,
        @Schema(description = "Pieces per recipe batch (recipes only)", nullable = true) Integer pieces,
        @Schema(description = "How far the data is trusted", example = "verified") String verification,
        @Schema(description = "Where the data comes from", example = "off") String source,
        @Schema(description = "How the search found it: alias, fts, trigram or recent") String matchType,
        @Schema(description = "Similarity of the match; null for recent foods", nullable = true) Double score) {

    static FoodCandidate of(FoodCandidateView view) {
        return new FoodCandidate(view.getId(), view.getName(), view.getBrand(),
                new Nutrients(view.getKcal(), view.getProtein(), view.getFat(), view.getCarbs()),
                view.getServingG(), view.getKind(), view.getPieces(), view.getVerification(), view.getSource(),
                view.getMatchType(), view.getScore());
    }
}
