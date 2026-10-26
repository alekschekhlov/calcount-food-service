package org.calcount.food.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AliasRequest(
        @Schema(description = "What the user wrote, e.g. \"yogur\"; stored normalized", example = "yogur") @NotBlank String alias,
        @Schema(description = "The food it stands for") @NotNull Long foodId,
        @Schema(description = "Internal user id") @NotNull Long userId) {}
