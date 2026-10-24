package org.calcount.food.source;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.calcount.food.ApiClient;
import org.calcount.food.Fixtures;
import org.calcount.food.IntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class ReferenceSearchApiTest {

    private static final String BANANA = SourceTestSupport.usdaFood("SR Legacy", 1105073, "Bananas, raw", null, 89);

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    WireMockServer wiremock;

    ApiClient api;
    Fixtures fx;
    long ruUser;

    @BeforeEach
    void data() {
        api = new ApiClient(port);
        fx = new Fixtures(jdbc);
        fx.clearCatalogue();
        wiremock.resetAll();
        ruUser = fx.user("Europe/Moscow", "ru", "RU");
    }

    @AfterEach
    void cleanUp() {
        fx.clearCatalogue();
    }

    private static String enc(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private ApiClient.Response reference(String q, String localName, String lang) {
        return api.get("/foods/reference-search?q=" + enc(q) + (localName == null ? "" : "&localName=" + enc(localName))
                + "&lang=" + lang);
    }

    @Test
    void aUsdaHitIsSavedUnderTheLocalNameAndFoundByItAfterwards() {
        SourceTestSupport.usda(wiremock, BANANA);

        var response = reference("banana", "Банан", "ru");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        var found = response.json();
        assertThat(found).hasSize(1);
        assertThat(found.get(0).get("name").asString()).isEqualTo("Банан");
        assertThat(found.get(0).get("matchType").asString()).isEqualTo("reference");
        assertThat(found.get(0).get("source").asString()).isEqualTo("reference");
        assertThat(found.get(0).get("per100g").get("kcal").asDouble()).isEqualTo(89.0);
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/fdc/v1/foods/search"))
                .withQueryParam("api_key", equalTo("test-key")).withQueryParam("query", equalTo("banana"))
                .withQueryParam("dataType", equalTo("Foundation,SR Legacy")).withQueryParam("pageSize", equalTo("5")));

        assertThat(jdbc.sql("SELECT source_ref FROM foods").query(String.class).single()).isEqualTo("1105073");
        assertThat(jdbc.sql("SELECT lang || ':' || name FROM food_names ORDER BY lang")
                .query(String.class).list()).containsExactly("en:Bananas, raw", "ru:Банан");

        var search = api.get("/foods/search?q=" + enc("бананы") + "&userId=" + ruUser + "&lang=ru");
        assertThat(search.json()).hasSize(1);
        assertThat(search.json().get(0).get("name").asString()).isEqualTo("Банан");
    }

    @Test
    void asecondSearchIsAnsweredFromOurOwnData() {
        SourceTestSupport.usda(wiremock, BANANA);
        reference("banana", "Банан", "ru");

        var again = reference("banana", "Банан", "ru");

        assertThat(again.json()).hasSize(1);
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/fdc/v1/foods/search")));
        assertThat(jdbc.sql("SELECT count(*) FROM foods").query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void theLocalNameIsOptional() {
        SourceTestSupport.usda(wiremock, BANANA);

        var found = reference("banana", null, "ru").json();

        assertThat(found.get(0).get("name").asString()).isEqualTo("Bananas, raw");
    }

    @Test
    void nothingFoundIsAnEmptyList() {
        SourceTestSupport.usda(wiremock);

        var response = reference("unobtainium", null, "en");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.json()).isEmpty();
    }

    @Test
    void foodsWithoutCompleteNutritionAreSkipped() {
        SourceTestSupport.usda(wiremock, "{\"fdcId\":9,\"description\":\"Empty\",\"foodNutrients\":[]}", BANANA);

        assertThat(reference("banana", null, "en").json()).hasSize(1);
    }

    @Test
    void aUsdaOutageIsNotAnEmptyAnswer() {
        wiremock.stubFor(get(urlPathEqualTo("/fdc/v1/foods/search")).willReturn(aResponse().withStatus(500)));

        assertThat(reference("banana", null, "en").status()).isEqualTo(503);
    }

    @Test
    void spainsChainSkipsTheSourceItDoesNotImplement() {
        SourceTestSupport.usda(wiremock, BANANA);

        var response = api.get("/foods/reference-search?q=banana&lang=es&country=ES");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        assertThat(response.json()).hasSize(1);
    }

    @Test
    void rejectsBadInput() {
        assertThat(reference("", null, "en").status()).isEqualTo(400);
        assertThat(reference("banana", null, "de").status()).isEqualTo(400);
        assertThat(api.get("/foods/reference-search?q=banana").status()).isEqualTo(400);
        wiremock.verify(0, anyRequestedFor(anyUrl()));
    }
}
