package org.calcount.food.catalog;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.calcount.food.domain.Language;
import org.calcount.food.idempotency.IdempotencyKeyInterceptor;
import org.calcount.food.idempotency.IdempotentExecutor;
import org.calcount.food.idempotency.IdempotentResponse;
import org.calcount.food.user.UserService;
import org.calcount.food.web.InvalidRequestException;
import org.calcount.food.web.NotFoundException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Foods")
class FoodController {

    private final FoodSearchService search;
    private final FoodCatalog catalog;
    private final UserService users;
    private final IdempotentExecutor executor;

    FoodController(FoodSearchService search, FoodCatalog catalog, UserService users, IdempotentExecutor executor) {
        this.search = search;
        this.catalog = catalog;
        this.users = users;
        this.executor = executor;
    }

    /** One food the user may see; the name is in lang, else in the user's language. */
    @Operation(summary = "One food by id",
            description = "A food the user may see (shared data or their own). The name is in `lang`, "
                    + "else in the user's language.")
    @ApiResponse(responseCode = "404", description = "No such food, or it belongs to another user", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @GetMapping("/foods/{id}")
    FoodCandidate byId(@Parameter(description = "Food id") @PathVariable long id,
            @Parameter(description = "Internal user id") @RequestParam long userId,
            @Parameter(description = "ru, es or en; default the user's language") @RequestParam(required = false) String lang) {
        Language language = lang != null ? language(lang) : Language.parse(users.get(userId).language())
                .orElse(Language.EN);
        users.get(userId);
        return catalog.byId(id, userId, language)
                .orElseThrow(() -> new NotFoundException("Food " + id + " not found"));
    }

    @Operation(summary = "Search foods by text",
            description = "Cascade: the user's aliases, full text search, then trigram similarity, over the "
                    + "user's own foods and the shared ones. Best match first; matchType says which step found it.")
    @GetMapping("/foods/search")
    List<FoodCandidate> search(@Parameter(description = "Free text, e.g. a product name") @RequestParam @NotBlank String q,
            @Parameter(description = "Internal user id") @RequestParam long userId,
            @Parameter(description = "ru, es or en: the language of the names returned") @RequestParam String lang,
            @Parameter(description = "ISO 3166-1 alpha-2 country, e.g. ES") @RequestParam(required = false) @Pattern(regexp = "^[A-Z]{2}$") String country,
            @Parameter(description = "Maximum results, 1 to 20") @RequestParam(defaultValue = "5") @Min(1) @Max(20) int limit) {
        return search.search(q, userId, language(lang), country, limit);
    }

    @Operation(summary = "Foods the user logged most recently",
            description = "Newest first; the matchType is `recent` and the score null.")
    @GetMapping("/users/{id}/recent-foods")
    List<FoodCandidate> recent(@Parameter(description = "Internal user id") @PathVariable long id,
            @Parameter(description = "Maximum results, 1 to 50") @RequestParam(defaultValue = "20") @Min(1) @Max(50) int limit) {
        return search.recent(id, limit);
    }

    /** Idempotency-Key is {request_id}:{item_index}: the hits of an alias grow once per request. */
    @Operation(summary = "Remember what the user calls a food",
            description = "Adds the alias, or counts another hit if it exists. The Idempotency-Key is "
                    + "{request_id}:{item_index}: the hits of an alias grow once per request.")
    @ApiResponse(responseCode = "404", description = "No such user or food", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @ApiResponse(responseCode = "422", description = "The Idempotency-Key was already used for a different request", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @ApiResponse(responseCode = "409", description = "The first request with this key is still running", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @PostMapping("/foods/aliases")
    ResponseEntity<AliasResponse> alias(@RequestHeader(IdempotencyKeyInterceptor.HEADER) String key,
            @Valid @RequestBody AliasRequest request) {
        return executor.execute(key, "POST /foods/aliases", request, AliasResponse.class,
                () -> new IdempotentResponse<>(200, search.addAlias(request))).toResponseEntity();
    }

    static Language language(String code) {
        return Language.parse(code)
                .orElseThrow(() -> new InvalidRequestException("lang must be ru, es or en, not '" + code + "'"));
    }
}
