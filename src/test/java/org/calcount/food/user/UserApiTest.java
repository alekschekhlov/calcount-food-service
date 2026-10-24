package org.calcount.food.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.calcount.food.ApiClient;
import org.calcount.food.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class UserApiTest {

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcClient jdbc;

    ApiClient api;

    @BeforeEach
    void client() {
        api = new ApiClient(port);
    }

    private static String external() {
        return UUID.randomUUID().toString();
    }

    @Test
    void firstMessageCreatesAUserWithDefaults() {
        var response = api.put("/identities/telegram/" + external(), "{}");

        assertThat(response.status()).isEqualTo(200);
        var user = response.json();
        assertThat(user.get("id").asLong()).isPositive();
        assertThat(user.get("timezone").asString()).isEqualTo("UTC");
        assertThat(user.get("language").asString()).isEqualTo("en");
        assertThat(user.get("country").isNull()).isTrue();
        // The defaults live in code: the row itself keeps nulls.
        assertThat(jdbc.sql("SELECT timezone IS NULL AND language IS NULL FROM users WHERE id = :id")
                .param("id", user.get("id").asLong()).query(Boolean.class).single()).isTrue();
        assertThat(user.get("shareOff").asBoolean()).isFalse();
    }

    @Test
    void suppliedDefaultsApplyOnlyWhenTheUserIsCreated() {
        String external = external();
        var first = api.put("/identities/telegram/" + external,
                "{\"timezone\":\"Europe/Madrid\",\"language\":\"es\"}").json();
        var second = api.put("/identities/telegram/" + external,
                "{\"timezone\":\"Asia/Tokyo\",\"language\":\"en\"}").json();

        assertThat(first.get("country").asString()).isEqualTo("ES");
        assertThat(first.get("language").asString()).isEqualTo("es");
        assertThat(second.get("id").asLong()).isEqualTo(first.get("id").asLong());
        assertThat(second.get("timezone").asString()).isEqualTo("Europe/Madrid");
        assertThat(second.get("language").asString()).isEqualTo("es");
    }

    @Test
    void twoFirstMessagesAtOnceCreateOneUser() {
        String external = external();
        List<CompletableFuture<Long>> calls = java.util.stream.IntStream.range(0, 8)
                .mapToObj(i -> CompletableFuture.supplyAsync(
                        () -> api.put("/identities/telegram/" + external, "{}").json().get("id").asLong()))
                .toList();
        List<Long> ids = calls.stream().map(CompletableFuture::join).distinct().toList();

        assertThat(ids).hasSize(1);
        assertThat(jdbc.sql("SELECT count(*) FROM user_identities WHERE external_id = :e")
                .param("e", external).query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void rejectsUnknownProviderTimezoneAndLanguage() {
        assertThat(api.put("/identities/carrier-pigeon/" + external(), "{}").status()).isEqualTo(400);
        assertThat(api.put("/identities/telegram/" + external(), "{\"timezone\":\"Mars/Base\"}").status())
                .isEqualTo(400);
        assertThat(api.put("/identities/telegram/" + external(), "{\"language\":\"de\"}").status())
                .isEqualTo(400);
    }

    private long newUser() {
        return api.put("/identities/telegram/" + external(), "{}").json().get("id").asLong();
    }

    @Test
    void putUpdatesTheFullState() {
        long id = newUser();
        var response = api.put("/users/" + id, """
                {"timezone":"Europe/Madrid","language":"es","country":"PT","dailyGoalKcal":2000,"shareOff":true}""");

        assertThat(response.status()).isEqualTo(200);
        var user = response.json();
        assertThat(user.get("timezone").asString()).isEqualTo("Europe/Madrid");
        assertThat(user.get("language").asString()).isEqualTo("es");
        assertThat(user.get("country").asString()).isEqualTo("PT");
        assertThat(user.get("dailyGoalKcal").asInt()).isEqualTo(2000);
        assertThat(user.get("shareOff").asBoolean()).isTrue();
    }

    @Test
    void aMissingCountryIsDerivedFromTheTimeZone() {
        long id = newUser();
        var user = api.put("/users/" + id,
                "{\"timezone\":\"Atlantic/Canary\",\"language\":\"es\",\"country\":null,\"shareOff\":false}").json();

        assertThat(user.get("country").asString()).isEqualTo("ES");
        assertThat(user.get("dailyGoalKcal").isNull()).isTrue();
    }

    @Test
    void repeatingAPutChangesNothing() {
        long id = newUser();
        String body = "{\"timezone\":\"Asia/Tokyo\",\"language\":\"en\",\"country\":\"JP\",\"shareOff\":false}";

        assertThat(api.put("/users/" + id, body).json()).isEqualTo(api.put("/users/" + id, body).json());
    }

    @Test
    void putRejectsBadValuesAndUnknownUsers() {
        long id = newUser();
        assertThat(api.put("/users/" + id,
                "{\"timezone\":\"Nope/Nope\",\"language\":\"ru\",\"shareOff\":false}").status()).isEqualTo(400);
        assertThat(api.put("/users/" + id,
                "{\"timezone\":\"Europe/Madrid\",\"language\":\"ru\",\"country\":\"esp\",\"shareOff\":false}")
                .status()).isEqualTo(400);
        assertThat(api.put("/users/" + id,
                "{\"timezone\":\"Europe/Madrid\",\"language\":\"ru\",\"dailyGoalKcal\":-5,\"shareOff\":false}")
                .status()).isEqualTo(400);
        assertThat(api.put("/users/" + id, "{\"timezone\":\"Europe/Madrid\"}").status()).isEqualTo(400);

        var missing = api.put("/users/999999999",
                "{\"timezone\":\"Europe/Madrid\",\"language\":\"ru\",\"shareOff\":false}");
        assertThat(missing.status()).isEqualTo(404);
        assertThat(missing.contentType()).contains("application/problem+json");
    }
}
