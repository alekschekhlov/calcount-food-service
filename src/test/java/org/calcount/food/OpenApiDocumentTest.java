package org.calcount.food;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

/**
 * The API description is generated from the controllers and committed as docs/openapi.yaml.
 * After an API change run {@code ./gradlew test --tests '*OpenApiDocumentTest' -Dopenapi.update=true}
 * and commit the new file.
 */
@IntegrationTest
class OpenApiDocumentTest {

    private static final Path COMMITTED = Path.of("docs/openapi.yaml");

    @Value("${local.server.port}")
    int port;

    private String generated() throws Exception {
        var response = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/v3/api-docs.yaml")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        return response.body();
    }

    @Test
    void everyEndpointIsDescribed() throws Exception {
        assertThat(generated()).contains("/identities/{provider}/{externalId}:", "/users/{id}:",
                "/users/{id}/usage:", "/users/{id}/recent-foods:", "/foods/{id}:", "/foods/search:",
                "/foods/barcode/{code}:", "/foods/reference-search:", "/foods/aliases:", "/entries:",
                "/entries/{id}:", "/entries/undo:", "/stats/day:", "/stats/range:", "/replies/{requestId}:");
    }

    @Test
    void everyOperationHasASummary() throws Exception {
        String yaml = generated();
        long operations = yaml.lines().filter(l -> l.matches("    (get|put|post|patch|delete):")).count();
        long summaries = yaml.lines().filter(l -> l.startsWith("      summary: ")).count();
        assertThat(operations).isPositive();
        assertThat(summaries).isEqualTo(operations);
    }

    @Test
    void postAndPatchDocumentTheIdempotencyKey() throws Exception {
        assertThat(generated()).contains("name: Idempotency-Key");
    }

    @Test
    void committedCopyIsCurrent() throws Exception {
        String yaml = generated();
        if (Boolean.getBoolean("openapi.update")) {
            Files.writeString(COMMITTED, yaml);
        }
        assertThat(COMMITTED).as("run with -Dopenapi.update=true to write it").exists();
        assertThat(Files.readString(COMMITTED)).isEqualTo(yaml);
    }
}
