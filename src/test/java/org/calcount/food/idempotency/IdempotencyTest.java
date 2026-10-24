package org.calcount.food.idempotency;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.calcount.food.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;

@IntegrationTest
@TestPropertySource(properties = "food.idempotency.lock-timeout=500ms")
class IdempotencyTest {

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    IdempotencyCleanup cleanup;

    @BeforeEach
    void reset() {
        IdempotencyTestController.RUNS.set(0);
        jdbc.sql("DELETE FROM idempotency_keys").update();
        jdbc.sql("DELETE FROM replies_sent").update();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json");
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String key, String json) throws Exception {
        var builder = request(path);
        if (key != null) {
            builder.header("Idempotency-Key", key);
        }
        return send(builder.POST(HttpRequest.BodyPublishers.ofString(json)).build());
    }

    private HttpResponse<String> patch(String path, String key, String json) throws Exception {
        return send(request(path).header("Idempotency-Key", key)
                .method("PATCH", HttpRequest.BodyPublishers.ofString(json)).build());
    }

    @Test
    void missingKeyIsRejectedWithAProblemDetail() throws Exception {
        var response = post("/test/echo", null, "{\"value\":\"a\"}");
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).contains("application/problem+json");
        assertThat(response.body()).contains("Idempotency-Key");
        assertThat(IdempotencyTestController.RUNS).hasValue(0);
    }

    @Test
    void missingKeyOnPatchIsRejectedToo() throws Exception {
        var response = send(request("/test/echo/1").method("PATCH",
                HttpRequest.BodyPublishers.ofString("{\"value\":\"a\"}")).build());
        assertThat(response.statusCode()).isEqualTo(400);
    }

    @Test
    void blankKeyIsRejected() throws Exception {
        assertThat(post("/test/echo", " ", "{\"value\":\"a\"}").statusCode()).isEqualTo(400);
    }

    @Test
    void tooLongKeyIsRejected() throws Exception {
        assertThat(post("/test/echo", "k".repeat(256), "{\"value\":\"a\"}").statusCode()).isEqualTo(400);
    }

    @Test
    void repeatWithSameKeyAndBodyReplaysTheStoredResponse() throws Exception {
        var first = post("/test/echo", "key-1", "{\"value\":\"a\"}");
        var second = post("/test/echo", "key-1", "{\"value\":\"a\"}");

        assertThat(first.statusCode()).isEqualTo(201);
        assertThat(second.statusCode()).isEqualTo(201);
        assertThat(second.body()).isEqualTo(first.body()).contains("\"run\":1");
        assertThat(IdempotencyTestController.RUNS).hasValue(1);
    }

    @Test
    void sameKeyWithDifferentBodyIsUnprocessable() throws Exception {
        post("/test/echo", "key-2", "{\"value\":\"a\"}");
        var second = post("/test/echo", "key-2", "{\"value\":\"b\"}");

        assertThat(second.statusCode()).isEqualTo(422);
        assertThat(second.headers().firstValue("Content-Type").orElse("")).contains("application/problem+json");
        assertThat(IdempotencyTestController.RUNS).hasValue(1);
    }

    @Test
    void differentKeysRunSeparately() throws Exception {
        post("/test/echo", "key-3a", "{\"value\":\"a\"}");
        var second = post("/test/echo", "key-3b", "{\"value\":\"a\"}");

        assertThat(second.body()).contains("\"run\":2");
    }

    @Test
    void theSameKeyOnAnotherEndpointIsIndependent() throws Exception {
        post("/test/echo", "key-4", "{\"value\":\"a\"}");
        var patched = patch("/test/echo/7", "key-4", "{\"value\":\"a\"}");

        assertThat(patched.statusCode()).isEqualTo(200);
        assertThat(patched.body()).contains("\"run\":2");
    }

    @Test
    void patchReplaysToo() throws Exception {
        patch("/test/echo/7", "key-5", "{\"value\":\"a\"}");
        var again = patch("/test/echo/7", "key-5", "{\"value\":\"a\"}");

        assertThat(again.body()).contains("\"run\":1");
        assertThat(IdempotencyTestController.RUNS).hasValue(1);
    }

    @Test
    void aFailedActionRollsBackItsKeyAndItsBusinessChange() throws Exception {
        UUID id = UUID.randomUUID();
        String json = "{\"requestId\":\"" + id + "\"}";

        assertThat(post("/test/reply?fail=true", "key-6", json).statusCode()).isEqualTo(500);
        assertThat(count("replies_sent")).isZero();
        assertThat(count("idempotency_keys")).isZero();

        // The retry with the same key runs the action again, now successfully.
        assertThat(post("/test/reply", "key-6", json).statusCode()).isEqualTo(201);
        assertThat(count("replies_sent")).isEqualTo(1);
        assertThat(count("idempotency_keys")).isEqualTo(1);
    }

    @Test
    void aRepeatDoesNotChangeTheBusinessDataTwice() throws Exception {
        String json = "{\"requestId\":\"" + UUID.randomUUID() + "\"}";
        post("/test/reply", "key-7", json);
        var again = post("/test/reply", "key-7", json);

        assertThat(again.statusCode()).isEqualTo(201);
        assertThat(count("replies_sent")).isEqualTo(1);
        assertThat(IdempotencyTestController.RUNS).hasValue(1);
    }

    @Test
    void aDuplicateWhileTheFirstRequestRunsGetsConflict() throws Exception {
        var first = CompletableFuture.supplyAsync(() -> {
            try {
                return post("/test/slow", "key-8", "{\"value\":\"a\"}");
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        Thread.sleep(300);

        var duplicate = post("/test/slow", "key-8", "{\"value\":\"a\"}");
        assertThat(duplicate.statusCode()).isEqualTo(409);
        assertThat(duplicate.headers().firstValue("Content-Type").orElse("")).contains("application/problem+json");

        assertThat(first.get().statusCode()).isEqualTo(201);
        // Once the first request has committed, a retry replays its response.
        var retry = post("/test/slow", "key-8", "{\"value\":\"a\"}");
        assertThat(retry.statusCode()).isEqualTo(201);
        assertThat(IdempotencyTestController.RUNS).hasValue(1);
    }

    @Test
    void cleanupDeletesOnlyKeysAndRepliesOlderThanRetention() {
        jdbc.sql("""
                INSERT INTO idempotency_keys (key, endpoint, request_hash, http_status, created_at)
                VALUES ('old', 'POST /x', 'h', 201, now() - interval '8 days'),
                       ('fresh', 'POST /x', 'h', 201, now() - interval '6 days')""").update();
        jdbc.sql("""
                INSERT INTO replies_sent (request_id, sent_at)
                VALUES (gen_random_uuid(), now() - interval '8 days'), (gen_random_uuid(), now())""").update();

        cleanup.deleteExpired();

        assertThat(jdbc.sql("SELECT key FROM idempotency_keys").query(String.class).list()).containsExactly("fresh");
        assertThat(count("replies_sent")).isEqualTo(1);
    }

    private int count(String table) {
        return jdbc.sql("SELECT count(*) FROM " + table).query(Integer.class).single();
    }
}
