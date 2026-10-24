package org.calcount.food.source;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.calcount.food.ApiClient;
import org.calcount.food.Fixtures;
import org.calcount.food.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;

/** Tight limits so the circuit breaker and the rate limiter trip within a few calls. */
@IntegrationTest
@TestPropertySource(properties = {
        "food.clients.breaker.window-size=3",
        "food.clients.breaker.minimum-calls=3",
        "food.clients.breaker.open-for=60s",
        "food.clients.usda.requests-per-hour=2"})
class SourceResilienceTest {

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    WireMockServer wiremock;

    ApiClient api;
    long user;

    @BeforeEach
    void data() {
        api = new ApiClient(port);
        user = new Fixtures(jdbc).user("Europe/Madrid", "es", "ES");
        wiremock.resetAll();
    }

    @Test
    void aSourceThatKeepsFailingIsNotCalledAnymore() {
        wiremock.stubFor(get(urlPathMatching("/api/v2/product/.*")).willReturn(aResponse().withStatus(500)));

        for (int i = 0; i < 3; i++) {
            assertThat(api.get("/foods/barcode/841000000000" + i + "?userId=" + user).status()).isEqualTo(503);
        }
        wiremock.verify(3, getRequestedFor(urlPathMatching("/api/v2/product/.*")));

        // The breaker is now open: the answer is still 503, but Open Food Facts is left alone.
        assertThat(api.get("/foods/barcode/8410000000009?userId=" + user).status()).isEqualTo(503);
        wiremock.verify(3, getRequestedFor(urlPathMatching("/api/v2/product/.*")));
    }

    @Test
    void callsBeyondTheRateLimitAreNotSentAndReportedAsUnavailable() {
        wiremock.stubFor(get(urlPathEqualTo("/fdc/v1/foods/search"))
                .willReturn(aResponse().withHeader("Content-Type", "application/json").withBody("{\"foods\":[]}")));

        assertThat(api.get("/foods/reference-search?q=aaa&lang=en").status()).isEqualTo(200);
        assertThat(api.get("/foods/reference-search?q=bbb&lang=en").status()).isEqualTo(200);
        assertThat(api.get("/foods/reference-search?q=ccc&lang=en").status()).isEqualTo(503);
        wiremock.verify(2, getRequestedFor(urlPathEqualTo("/fdc/v1/foods/search")));
    }
}
