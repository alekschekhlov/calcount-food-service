package org.calcount.food.catalog;

import io.swagger.v3.oas.annotations.media.Schema;

public record AliasResponse(
        @Schema(description = "The alias as stored (normalized)") String alias,
        @Schema(description = "The food it stands for") long foodId,
        @Schema(description = "How many times the user has used it") int hits) {}
