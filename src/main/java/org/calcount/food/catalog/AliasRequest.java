package org.calcount.food.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AliasRequest(@NotBlank String alias, @NotNull Long foodId, @NotNull Long userId) {}
