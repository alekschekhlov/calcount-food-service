package org.calcount.food;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Minimal JSON-over-HTTP client for tests against the running application. */
public class ApiClient {

    public record Response(int status, String body, String contentType) {
        public JsonNode json() {
            return MAPPER.readTree(body);
        }
    }

    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    private final String base;

    public ApiClient(int port) {
        this.base = "http://localhost:" + port;
    }

    public Response get(String path) {
        return send(builder(path).GET().build());
    }

    public Response put(String path, String json) {
        return send(builder(path).PUT(HttpRequest.BodyPublishers.ofString(json)).build());
    }

    public Response delete(String path) {
        return send(builder(path).DELETE().build());
    }

    public Response post(String path, String key, String json) {
        return send(withKey(builder(path), key).POST(HttpRequest.BodyPublishers.ofString(json)).build());
    }

    public Response post(String path, String json) {
        return post(path, UUID.randomUUID().toString(), json);
    }

    public Response patch(String path, String key, String json) {
        return send(withKey(builder(path), key).method("PATCH", HttpRequest.BodyPublishers.ofString(json)).build());
    }

    public Response patch(String path, String json) {
        return patch(path, UUID.randomUUID().toString(), json);
    }

    private HttpRequest.Builder builder(String path) {
        return HttpRequest.newBuilder(URI.create(base + path)).header("Content-Type", "application/json");
    }

    private static HttpRequest.Builder withKey(HttpRequest.Builder builder, String key) {
        return key == null ? builder : builder.header("Idempotency-Key", key);
    }

    private static Response send(HttpRequest request) {
        try {
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            return new Response(response.statusCode(), response.body(),
                    response.headers().firstValue("Content-Type").orElse(""));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
