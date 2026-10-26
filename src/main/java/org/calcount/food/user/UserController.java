package org.calcount.food.user;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Users")
class UserController {

    private final UserService service;

    UserController(UserService service) {
        this.service = service;
    }

    /**
     * Idempotent by method: the same account always maps to the same user. A new user gets the defaults
     * from the body (time zone and language) and a country derived from the time zone.
     */
    @Operation(summary = "Find or create the user behind an external account",
            description = "Returns the internal user for (provider, externalId), creating it on first sight. "
                    + "The body is optional and only used when the user is created.")
    @PutMapping("/identities/{provider}/{externalId}")
    UserResponse identity(@Parameter(description = "Identity provider, e.g. telegram", example = "telegram") @PathVariable String provider,
            @Parameter(description = "Account id at the provider, e.g. the Telegram chat id", example = "123456789")
            @PathVariable String externalId,
            @RequestBody(required = false) IdentityRequest defaults) {
        return service.resolveIdentity(provider, externalId, defaults);
    }

    @Operation(summary = "Replace the preferences of a user",
            description = "Takes the full mutable state. A null country is derived from the time zone.")
    @ApiResponse(responseCode = "200", description = "The user as stored")
    @ApiResponse(responseCode = "404", description = "No such user", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @PutMapping("/users/{id}")
    UserResponse update(@Parameter(description = "Internal user id") @PathVariable long id, @Valid @RequestBody UserUpdateRequest request) {
        return service.update(id, request);
    }
}
