package org.calcount.food;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

@IntegrationTest
class HealthProbesTest {

    @Value("${local.server.port}")
    int port;

    private HttpResponse<String> get(String path) throws Exception {
        return HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void livenessIsUp() throws Exception {
        var response = get("/actuator/health/liveness");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("UP");
    }

    @Test
    void readinessIncludesTheDatabase() throws Exception {
        var response = get("/actuator/health/readiness");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("UP").contains("\"db\"");
    }

    @Test
    void livenessDoesNotDependOnTheDatabase() throws Exception {
        assertThat(get("/actuator/health/liveness").body()).doesNotContain("\"db\"");
    }

    @Test
    void prometheusEndpointIsExposed() throws Exception {
        assertThat(get("/actuator/prometheus").statusCode()).isEqualTo(200);
    }
}
