package org.calcount.food.source;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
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
class BarcodeLookupApiTest {

    private static final String BARCODE = "8410000000000";

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    WireMockServer wiremock;

    ApiClient api;
    Fixtures fx;
    long esUser;
    long usUser;

    @BeforeEach
    void data() {
        api = new ApiClient(port);
        fx = new Fixtures(jdbc);
        fx.clearCatalogue();
        wiremock.resetAll();
        esUser = fx.user("Europe/Madrid", "es", "ES");
        usUser = fx.user("America/New_York", "en", "US");
    }

    @AfterEach
    void cleanUp() {
        fx.clearCatalogue();
    }

    private ApiClient.Response lookup(long userId, String code) {
        return api.get("/foods/barcode/" + code + "?userId=" + userId);
    }

    private long foods() {
        return jdbc.sql("SELECT count(*) FROM foods").query(Long.class).single();
    }

    @Test
    void ownDataComesFirstAndNoOutsideCallIsMade() {
        long id = fx.food("granola", "Kellogg", "5000000000017", null, 450, 8, 15, 65, "{}");
        fx.name(id, "en", "Granola");

        var response = lookup(esUser, "5000000000017");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.json().get("id").asLong()).isEqualTo(id);
        assertThat(response.json().get("matchType").asString()).isEqualTo("barcode");
        wiremock.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void aPersonalCopyBeatsTheSharedRecord() {
        long shared = fx.food("oat drink", "Alpro", "5411188119098", null, 45, 0.4, 1.5, 6.6, "{}");
        long personal = fx.food("oat drink", "Alpro", "5411188119098", esUser, 50, 0.5, 1.6, 7, "{}");

        assertThat(lookup(esUser, "5411188119098").json().get("id").asLong()).isEqualTo(personal);
        assertThat(lookup(usUser, "5411188119098").json().get("id").asLong()).isEqualTo(shared);
    }

    @Test
    void anOpenFoodFactsHitIsSavedAndNextTimeComesFromOurData() {
        SourceTestSupport.off(wiremock, BARCODE, SourceTestSupport.YOGURT);

        var first = lookup(esUser, BARCODE);

        assertThat(first.status()).as(first.body()).isEqualTo(200);
        var food = first.json();
        assertThat(food.get("name").asString()).isEqualTo("Yogur natural");
        assertThat(food.get("brand").asString()).isEqualTo("Hacendado");
        assertThat(food.get("per100g").get("kcal").asDouble()).isEqualTo(61.0);
        assertThat(food.get("servingG").asDouble()).isEqualTo(125.0);
        assertThat(food.get("source").asString()).isEqualTo("off");
        assertThat(food.get("verification").asString()).isEqualTo("verified");
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/api/v2/product/" + BARCODE + ".json"))
                .withQueryParam("cc", equalTo("es")).withQueryParam("lc", equalTo("es"))
                .withQueryParam("fields", containing("nutriments"))
                .withHeader("User-Agent", containing("CalorieBot")));

        var row = jdbc.sql("SELECT source, source_ref, barcode, array_to_string(countries, ',') AS countries "
                + "FROM foods WHERE id = :id").param("id", food.get("id").asLong())
                .query((rs, n) -> rs.getString(1) + "|" + rs.getString(2) + "|" + rs.getString(3) + "|"
                        + rs.getString(4)).single();
        assertThat(row).isEqualTo("off|" + BARCODE + "|" + BARCODE + "|ES,PT");
        assertThat(jdbc.sql("SELECT lang FROM food_names WHERE food_id = :id ORDER BY lang")
                .param("id", food.get("id").asLong()).query(String.class).list()).containsExactly("en", "es");

        var second = lookup(esUser, BARCODE);
        assertThat(second.json().get("id").asLong()).isEqualTo(food.get("id").asLong());
        wiremock.verify(1, anyRequestedFor(anyUrl()));
        assertThat(foods()).isEqualTo(1);
    }

    @Test
    void anEan13WithALeadingZeroIsLookedUpAsTheUpc() {
        SourceTestSupport.off(wiremock, "012345678905", SourceTestSupport.YOGURT.replace(BARCODE, "012345678905"));

        var response = lookup(esUser, "0012345678905");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        assertThat(jdbc.sql("SELECT barcode FROM foods").query(String.class).single()).isEqualTo("012345678905");
    }

    @Test
    void aProductOpenFoodFactsDoesNotKnowIsNotFound() {
        SourceTestSupport.off(wiremock, BARCODE, "{\"code\":\"" + BARCODE + "\",\"status\":0,"
                + "\"status_verbose\":\"product not found\"}");

        var response = lookup(esUser, BARCODE);

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.contentType()).contains("application/problem+json");
        assertThat(foods()).isZero();
    }

    @Test
    void anHttp404FromOpenFoodFactsIsAlsoNotFound() {
        wiremock.stubFor(get(urlPathEqualTo("/api/v2/product/" + BARCODE + ".json"))
                .willReturn(aResponse().withStatus(404)));

        assertThat(lookup(esUser, BARCODE).status()).isEqualTo(404);
    }

    @Test
    void nutritionThatFailsTheChecksIsNeverSaved() {
        SourceTestSupport.off(wiremock, BARCODE, """
                {"status":1,"product":{"product_name":"Per serving","lang":"es",
                 "nutriments":{"energy-kcal_100g":300,"proteins_100g":60,"fat_100g":40,"carbohydrates_100g":30}}}""");

        assertThat(lookup(esUser, BARCODE).status()).isEqualTo(404);
        assertThat(foods()).isZero();
    }

    @Test
    void anOutageIsNotReportedAsNotFound() {
        wiremock.stubFor(get(urlPathEqualTo("/api/v2/product/" + BARCODE + ".json"))
                .willReturn(aResponse().withStatus(503)));

        var down = lookup(esUser, BARCODE);
        assertThat(down.status()).isEqualTo(503);
        assertThat(down.contentType()).contains("application/problem+json");
        assertThat(foods()).isZero();

        // The source recovers: the same lookup now succeeds.
        wiremock.resetAll();
        SourceTestSupport.off(wiremock, BARCODE, SourceTestSupport.YOGURT);
        assertThat(lookup(esUser, BARCODE).status()).isEqualTo(200);
    }

    @Test
    void usBarcodesAlsoTryUsdaBrandedWithAnExactMatch() {
        wiremock.stubFor(get(urlPathEqualTo("/api/v2/product/012345678905.json"))
                .willReturn(aResponse().withStatus(404)));
        SourceTestSupport.usda(wiremock,
                SourceTestSupport.usdaFood("Branded", 111, "DECOY YOGURT", "012345678900", 99),
                SourceTestSupport.usdaFood("Branded", 222, "GREEK YOGURT", "0012345678905", 59));

        var response = lookup(usUser, "012345678905");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        assertThat(response.json().get("name").asString()).isEqualTo("GREEK YOGURT");
        assertThat(response.json().get("source").asString()).isEqualTo("usda_branded");
        assertThat(response.json().get("brand").asString()).isEqualTo("Chobani LLC");
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/fdc/v1/foods/search"))
                .withQueryParam("api_key", equalTo("test-key")).withQueryParam("dataType", equalTo("Branded"))
                .withQueryParam("query", equalTo("012345678905")));
        assertThat(jdbc.sql("SELECT source_ref FROM foods").query(String.class).single()).isEqualTo("222");
    }

    @Test
    void usdaBrandedWithoutAnExactMatchIsNotFound() {
        wiremock.stubFor(get(urlPathEqualTo("/api/v2/product/012345678905.json"))
                .willReturn(aResponse().withStatus(404)));
        SourceTestSupport.usda(wiremock, SourceTestSupport.usdaFood("Branded", 111, "DECOY", "012345678900", 99));

        assertThat(lookup(usUser, "012345678905").status()).isEqualTo(404);
        assertThat(foods()).isZero();
    }

    @Test
    void outsideTheUsUsdaBrandedIsNotCalled() {
        wiremock.stubFor(get(urlPathEqualTo("/api/v2/product/012345678905.json"))
                .willReturn(aResponse().withStatus(404)));

        assertThat(lookup(esUser, "012345678905").status()).isEqualTo(404);
        wiremock.verify(0, getRequestedFor(urlPathEqualTo("/fdc/v1/foods/search")));
    }

    @Test
    void anExplicitCountryOverridesTheStoredOne() {
        wiremock.stubFor(get(urlPathEqualTo("/api/v2/product/012345678905.json"))
                .willReturn(aResponse().withStatus(404)));
        SourceTestSupport.usda(wiremock, SourceTestSupport.usdaFood("Branded", 222, "GREEK YOGURT", "012345678905", 59));

        var response = api.get("/foods/barcode/012345678905?userId=" + esUser + "&country=US");

        assertThat(response.status()).isEqualTo(200);
    }

    @Test
    void rejectsBadInput() {
        assertThat(lookup(esUser, "123").status()).isEqualTo(400);
        assertThat(lookup(esUser, "84100000000ab").status()).isEqualTo(400);
        assertThat(lookup(987654321L, BARCODE).status()).isEqualTo(404);
        assertThat(api.get("/foods/barcode/" + BARCODE + "?userId=" + esUser + "&lang=de").status()).isEqualTo(400);
        assertThat(api.get("/foods/barcode/" + BARCODE + "?userId=" + esUser + "&country=esp").status())
                .isEqualTo(400);
        wiremock.verify(0, anyRequestedFor(anyUrl()));
    }
}
