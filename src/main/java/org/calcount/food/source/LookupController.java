package org.calcount.food.source;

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
class LookupController {

    private final SourceRouter router;
    private final UserService users;

    LookupController(SourceRouter router, UserService users) {
        this.router = router;
        this.users = users;
    }

    /** Own data, then the chain of the user's country. 404 if nothing, 503 if a source was down. */
    @GetMapping("/foods/barcode/{code}")
    FoodCandidate barcode(@PathVariable String code, @RequestParam long userId,
            @RequestParam(required = false) @Pattern(regexp = "^[A-Z]{2}$") String country,
            @RequestParam(required = false) String lang) {
        String normalized = Barcodes.normalize(code)
                .orElseThrow(() -> new InvalidRequestException("A barcode is 8 to 14 digits"));
        UserResponse user = users.get(userId);
        return router.byBarcode(normalized, userId, locale(country != null ? country : user.country(),
                lang != null ? lang : user.language()));
    }

    /** USDA Foundation and SR Legacy by English name; hits are saved under localName too. */
    @GetMapping("/foods/reference-search")
    List<FoodCandidate> reference(@RequestParam @NotBlank String q, @RequestParam(required = false) String localName,
            @RequestParam String lang, @RequestParam(required = false) @Pattern(regexp = "^[A-Z]{2}$") String country) {
        return router.reference(q.trim(), localName, locale(country, lang));
    }

    private static UserLocale locale(String country, String lang) {
        Language language = Language.parse(lang)
                .orElseThrow(() -> new InvalidRequestException("lang must be ru, es or en, not '" + lang + "'"));
        return new UserLocale(country, language.code());
    }
}
