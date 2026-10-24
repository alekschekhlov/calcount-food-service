package org.calcount.food.source;

import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** USDA FoodData Central search, shared by the reference and the branded source (one rate limit). */
@Component
class UsdaClient {

    private static final Logger log = LoggerFactory.getLogger(UsdaClient.class);

    private final RestClient client;
    private final SourceGuard guard;
    private final String apiKey;

    UsdaClient(ClientProperties properties) {
        var usda = properties.usda();
        this.client = HttpClients.restClient(usda.baseUrl()).build();
        this.guard = new SourceGuard("usda", usda.requestsPerHour(), Duration.ofHours(1), properties.breaker());
        this.apiKey = usda.apiKey();
        if (apiKey.isBlank()) {
            log.warn("USDA_API_KEY is not set: the usda and usda-branded sources are disabled");
        }
    }

    boolean configured() {
        return !apiKey.isBlank();
    }

    /** The "foods" array of a search; dataTypes is e.g. "Foundation,SR Legacy" or "Branded". */
    JsonNode search(String query, String dataTypes, int pageSize) {
        return guard.call(() -> {
            String body = client.get().uri(uri -> uri.path("/fdc/v1/foods/search")
                    .queryParam("api_key", "{key}").queryParam("query", "{query}")
                    .queryParam("dataType", "{types}").queryParam("pageSize", pageSize)
                    .build(Map.of("key", apiKey, "query", query, "types", dataTypes))).retrieve().body(String.class);
            return body == null ? HttpClients.JSON.createArrayNode() : HttpClients.JSON.readTree(body).path("foods");
        });
    }
}
