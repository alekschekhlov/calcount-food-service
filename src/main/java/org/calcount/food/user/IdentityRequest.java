package org.calcount.food.user;

import io.swagger.v3.oas.annotations.media.Schema;

/** Defaults for a user that does not exist yet; ignored when the identity is already known. */
public record IdentityRequest(
        @Schema(description = "IANA time zone for a new user", example = "Europe/Madrid", nullable = true) String timezone,
        @Schema(description = "ru, es or en for a new user", example = "es", nullable = true) String language) {}
