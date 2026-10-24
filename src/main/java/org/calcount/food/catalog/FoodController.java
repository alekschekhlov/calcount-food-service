package org.calcount.food.catalog;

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
    @GetMapping("/foods/{id}")
    FoodCandidate byId(@PathVariable long id, @RequestParam long userId,
            @RequestParam(required = false) String lang) {
        Language language = lang != null ? language(lang) : Language.parse(users.get(userId).language())
                .orElse(Language.EN);
        users.get(userId);
        return catalog.byId(id, userId, language)
                .orElseThrow(() -> new NotFoundException("Food " + id + " not found"));
    }

    @GetMapping("/foods/search")
    List<FoodCandidate> search(@RequestParam @NotBlank String q, @RequestParam long userId,
            @RequestParam String lang,
            @RequestParam(required = false) @Pattern(regexp = "^[A-Z]{2}$") String country,
            @RequestParam(defaultValue = "5") @Min(1) @Max(20) int limit) {
        return search.search(q, userId, language(lang), country, limit);
    }

    @GetMapping("/users/{id}/recent-foods")
    List<FoodCandidate> recent(@PathVariable long id, @RequestParam(defaultValue = "20") @Min(1) @Max(50) int limit) {
        return search.recent(id, limit);
    }

    /** Idempotency-Key is {request_id}:{item_index}: the hits of an alias grow once per request. */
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
