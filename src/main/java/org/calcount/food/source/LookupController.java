package org.calcount.food.source;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.calcount.food.catalog.FoodCandidate;
import org.calcount.food.domain.Language;
import org.calcount.food.user.UserResponse;
import org.calcount.food.user.UserService;
import org.calcount.food.web.InvalidRequestException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Foods")
class LookupController {

    private final SourceRouter router;
    private final UserService users;

    LookupController(SourceRouter router, UserService users) {
        this.router = router;
        this.users = users;
    }

    /** Own data, then the chain of the user's country. 404 if nothing, 503 if a source was down. */
    @Operation(summary = "Find a product by barcode",
            description = "Looks in own data first, then in the external sources configured for the country "
                    + "(Open Food Facts, USDA branded). A product found outside is saved, so the next lookup is local.")
    @ApiResponse(responseCode = "404", description = "Nothing found in any source", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @ApiResponse(responseCode = "503", description = "No product found and at least one source was unavailable; retry later", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @GetMapping("/foods/barcode/{code}")
    FoodCandidate barcode(@Parameter(description = "EAN-8, UPC-A, EAN-13 or GTIN-14: 8 to 14 digits", example = "8410000000009") @PathVariable String code,
            @Parameter(description = "Internal user id") @RequestParam long userId,
            @Parameter(description = "ISO country; default the user's") @RequestParam(required = false) @Pattern(regexp = "^[A-Z]{2}$") String country,
            @Parameter(description = "ru, es or en; default the user's") @RequestParam(required = false) String lang) {
        String normalized = Barcodes.normalize(code)
                .orElseThrow(() -> new InvalidRequestException("A barcode is 8 to 14 digits"));
        UserResponse user = users.get(userId);
        return router.byBarcode(normalized, userId, locale(country != null ? country : user.country(),
                lang != null ? lang : user.language()));
    }

    /** USDA Foundation and SR Legacy by English name; hits are saved under localName too. */
    @Operation(summary = "Search the USDA reference foods",
            description = "Generic foods (Foundation and SR Legacy) by English name. Hits are saved, and "
                    + "also under `localName` when given, so the next search finds them locally.")
    @ApiResponse(responseCode = "503", description = "USDA is unavailable; retry later", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @GetMapping("/foods/reference-search")
    List<FoodCandidate> reference(@Parameter(description = "English food name, e.g. \"chicken breast\"") @RequestParam @NotBlank String q,
            @Parameter(description = "The name in the user's language, saved as a name of the hit") @RequestParam(required = false) String localName,
            @Parameter(description = "ru, es or en") @RequestParam String lang,
            @Parameter(description = "ISO 3166-1 alpha-2 country") @RequestParam(required = false) @Pattern(regexp = "^[A-Z]{2}$") String country) {
        return router.reference(q.trim(), localName, locale(country, lang));
    }

    private static UserLocale locale(String country, String lang) {
        Language language = Language.parse(lang)
                .orElseThrow(() -> new InvalidRequestException("lang must be ru, es or en, not '" + lang + "'"));
        return new UserLocale(country, language.code());
    }
}
