package org.calcount.food.usage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.calcount.food.ApiClient;
import org.calcount.food.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

@IntegrationTest
class UsageApiTest {

    @Value("${local.server.port}")
    int port;

    ApiClient api;
    long userId;

    @BeforeEach
    void user() {
        api = new ApiClient(port);
        userId = api.put("/identities/telegram/" + UUID.randomUUID(), "{}").json().get("id").asLong();
    }

    private static String usage(String model, int input, int output) {
        return """
                {"date":"2026-10-24","model":"%s","inputTokens":%d,"outputTokens":%d,
                 "cacheReadTokens":50,"cacheWriteTokens":10}""".formatted(model, input, output);
    }

    @Test
    void addsTheTokensOfOneClaudeCall() {
        var response = api.post("/users/" + userId + "/usage", "call-" + UUID.randomUUID(),
                usage("claude-haiku-5-5", 1000, 200));
        assertThat(response.status()).isEqualTo(204);

        var rows = api.get("/users/" + userId + "/usage?from=2026-10-24&to=2026-10-24").json();
        assertThat(rows).hasSize(1);
        var row = rows.get(0);
        assertThat(row.get("date").asString()).isEqualTo("2026-10-24");
        assertThat(row.get("model").asString()).isEqualTo("claude-haiku-5-5");
        assertThat(row.get("requests").asInt()).isEqualTo(1);
        assertThat(row.get("inputTokens").asLong()).isEqualTo(1000);
        assertThat(row.get("outputTokens").asLong()).isEqualTo(200);
        assertThat(row.get("cacheReadTokens").asLong()).isEqualTo(50);
        assertThat(row.get("cacheWriteTokens").asLong()).isEqualTo(10);
    }

    @Test
    void anHttpRetryOfTheSameCallIsCountedOnce() {
        String callId = "call-" + UUID.randomUUID();
        api.post("/users/" + userId + "/usage", callId, usage("claude-haiku-5-5", 1000, 200));
        var retry = api.post("/users/" + userId + "/usage", callId, usage("claude-haiku-5-5", 1000, 200));

        assertThat(retry.status()).isEqualTo(204);
        var row = api.get("/users/" + userId + "/usage?from=2026-10-24&to=2026-10-24").json().get(0);
        assertThat(row.get("requests").asInt()).isEqualTo(1);
        assertThat(row.get("inputTokens").asLong()).isEqualTo(1000);
    }

    @Test
    void anotherCallAddsToTheSameDayAndModel() {
        api.post("/users/" + userId + "/usage", usage("claude-haiku-5-5", 1000, 200));
        api.post("/users/" + userId + "/usage", usage("claude-haiku-5-5", 500, 100));
        api.post("/users/" + userId + "/usage", usage("claude-opus-5-5", 7, 3));

        var rows = api.get("/users/" + userId + "/usage?from=2026-10-01&to=2026-10-31").json();
        assertThat(rows).hasSize(2);
        var haiku = rows.get(0);
        assertThat(haiku.get("model").asString()).isEqualTo("claude-haiku-5-5");
        assertThat(haiku.get("requests").asInt()).isEqualTo(2);
        assertThat(haiku.get("inputTokens").asLong()).isEqualTo(1500);
        assertThat(haiku.get("outputTokens").asLong()).isEqualTo(300);
        assertThat(rows.get(1).get("model").asString()).isEqualTo("claude-opus-5-5");
    }

    @Test
    void theRangeOnlyReturnsItsOwnDays() {
        api.post("/users/" + userId + "/usage", usage("claude-haiku-5-5", 1, 1));

        assertThat(api.get("/users/" + userId + "/usage?from=2026-11-01&to=2026-11-30").json()).isEmpty();
    }

    @Test
    void rejectsBadInput() {
        assertThat(api.post("/users/" + userId + "/usage", usage("m", -1, 0)).status()).isEqualTo(400);
        assertThat(api.post("/users/" + userId + "/usage", "{\"model\":\"m\"}").status()).isEqualTo(400);
        assertThat(api.get("/users/" + userId + "/usage?from=2026-10-31&to=2026-10-01").status()).isEqualTo(400);
        assertThat(api.get("/users/" + userId + "/usage?from=2020-01-01&to=2026-10-01").status()).isEqualTo(400);
    }

    @Test
    void anUnknownUserIsNotFound() {
        String callId = "call-" + UUID.randomUUID();
        var response = api.post("/users/987654321/usage", callId, usage("claude-haiku-5-5", 1, 1));

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.contentType()).contains("application/problem+json");
    }
}
