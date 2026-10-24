package org.calcount.food.source;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.calcount.food.catalog.FoodData;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/**
 * Open Food Facts: the main barcode source in every country. The country decides the language of
 * the names (cc, lc); text search is not part of API v2, so {@link #search} is empty.
 */
@Component
class OffSource implements FoodSource {

    private static final String FIELDS = "code,product_name,product_name_ru,product_name_es,product_name_en,"
            + "brands,nutriments,serving_quantity,countries_tags,lang";

    private final RestClient client;
    private final SourceGuard guard;

    OffSource(ClientProperties properties) {
        var off = properties.off();
        this.client = HttpClients.restClient(off.baseUrl())
                .defaultHeader(HttpHeaders.USER_AGENT, off.userAgent())
                .build();
        this.guard = new SourceGuard("off", off.requestsPerMinute(), Duration.ofMinutes(1), properties.breaker());
    }

    @Override
    public String id() {
        return "off";
    }

    @Override
    public Optional<FoodData> byBarcode(String code, UserLocale locale) {
        JsonNode response = guard.call(() -> fetch(code, locale));
        return response == null ? Optional.empty() : OffProductMapper.map(response, code, locale);
    }

    @Override
    public List<FoodData> search(String query, UserLocale locale) {
        return List.of();
    }

    /** Null when the product does not exist: a miss is not a failure for the circuit breaker. */
    private JsonNode fetch(String code, UserLocale locale) {
        try {
            String body = client.get().uri(uri -> {
                uri.path("/api/v2/product/{code}.json");
                if (locale.country() != null) {
                    uri.queryParam("cc", locale.country().toLowerCase(java.util.Locale.ROOT));
                }
                return uri.queryParam("lc", locale.language()).queryParam("fields", FIELDS).build(code);
            }).retrieve().body(String.class);
            return body == null ? null : HttpClients.JSON.readTree(body);
        } catch (HttpClientErrorException.NotFound e) {
            return null;
        }
    }
}
