package org.calcount.food.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.calcount.food.ApiClient;
import org.calcount.food.Fixtures;
import org.calcount.food.IntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;

@IntegrationTest
class RecentFoodsAndAliasTest {

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcClient jdbc;

    ApiClient api;
    Fixtures fx;
    long user;
    long otherUser;
    long banana;
    long beet;
    long oats;

    @BeforeEach
    void data() {
        api = new ApiClient(port);
        fx = new Fixtures(jdbc);
        fx.clearCatalogue();
        user = fx.user("Europe/Madrid", "es", "ES");
        otherUser = fx.user("Europe/Moscow", "ru", "RU");
        banana = fx.food("banana", 89, 1.1, 0.3, 22.8);
        fx.name(banana, "es", "Plátano");
        fx.name(banana, "en", "Banana");
        beet = fx.food("beet", 43, 1.6, 0.2, 9.6);
        fx.name(beet, "en", "Beet");
        oats = fx.food("oats", 379, 13, 6.5, 67);
    }

    private List<Long> ids(JsonNode list) {
        List<Long> ids = new ArrayList<>();
        list.forEach(c -> ids.add(c.get("id").asLong()));
        return ids;
    }

    @AfterEach
    void cleanUp() {
        fx.clearCatalogue();
    }

    @Test
    void recentFoodsAreDistinctNewestFirstAndNamedInTheUsersLanguage() {
        fx.entry(user, banana, "banana", 100, 89, "2026-10-22");
        fx.entry(user, beet, "beet", 100, 43, "2026-10-23");
        fx.entry(user, banana, "banana", 100, 89, "2026-10-24");
        fx.entry(user, null, "mystery estimate", 100, 50, "2026-10-24");

        var response = api.get("/users/" + user + "/recent-foods");

        assertThat(response.status()).isEqualTo(200);
        var foods = response.json();
        assertThat(ids(foods)).containsExactly(banana, beet);
        assertThat(foods.get(0).get("name").asString()).isEqualTo("Plátano");
        assertThat(foods.get(0).get("matchType").asString()).isEqualTo("recent");
        assertThat(foods.get(0).get("per100g").get("kcal").asDouble()).isEqualTo(89.0);
        assertThat(foods.get(1).get("name").asString()).isEqualTo("Beet");
    }

    @Test
    void recentFoodsSkipDeletedEntriesAndOtherUsers() {
        fx.softDelete(fx.entry(user, banana, "banana", 100, 89, "2026-10-24"));
        fx.entry(otherUser, beet, "beet", 100, 43, "2026-10-24");
        fx.entry(user, oats, "oats", 50, 190, "2026-10-24");

        assertThat(ids(api.get("/users/" + user + "/recent-foods").json())).containsExactly(oats);
    }

    @Test
    void recentFoodsHonourTheLimit() {
        fx.entry(user, banana, "banana", 100, 89, "2026-10-22");
        fx.entry(user, beet, "beet", 100, 43, "2026-10-23");
        fx.entry(user, oats, "oats", 50, 190, "2026-10-24");

        assertThat(ids(api.get("/users/" + user + "/recent-foods?limit=2").json())).containsExactly(oats, beet);
        assertThat(api.get("/users/" + user + "/recent-foods?limit=0").status()).isEqualTo(400);
        assertThat(api.get("/users/987654321/recent-foods").status()).isEqualTo(404);
    }

    private String alias(String alias, long foodId, long userId) {
        return """
                {"alias":"%s","foodId":%d,"userId":%d}""".formatted(alias, foodId, userId);
    }

    private int hits(String normalizedAlias) {
        return jdbc.sql("SELECT hits FROM food_aliases WHERE alias = :a").param("a", normalizedAlias)
                .query(Integer.class).single();
    }

    @Test
    void anAliasOfASharedFoodIsShared() {
        var response = api.post("/foods/aliases", "r1:0", alias("  Plátanos  ", banana, user));

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.json().get("alias").asString()).isEqualTo("platanos");
        assertThat(response.json().get("foodId").asLong()).isEqualTo(banana);
        assertThat(response.json().get("hits").asInt()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT owner_user_id FROM food_aliases WHERE alias = 'platanos'")
                .query(Long.class).optional()).isEmpty();
    }

    @Test
    void anAliasOfAPersonalFoodBelongsToItsOwner() {
        long syrniki = fx.food("syrniki", null, null, user, 220, 14, 9, 20, "{}");

        api.post("/foods/aliases", alias("syrniki", syrniki, user));

        assertThat(jdbc.sql("SELECT owner_user_id FROM food_aliases WHERE alias = 'syrniki'")
                .query(Long.class).single()).isEqualTo(user);
    }

    @Test
    void hitsGrowOncePerRequestKey() {
        api.post("/foods/aliases", "r2:0", alias("bananas", banana, user));
        api.post("/foods/aliases", "r2:0", alias("bananas", banana, user));
        assertThat(hits("bananas")).isEqualTo(1);

        api.post("/foods/aliases", "r3:0", alias("Bananas", banana, user));
        assertThat(hits("bananas")).isEqualTo(2);
    }

    @Test
    void anExistingAliasKeepsItsFood() {
        api.post("/foods/aliases", "r4:0", alias("snack", banana, user));
        var again = api.post("/foods/aliases", "r5:0", alias("snack", beet, user));

        assertThat(again.json().get("foodId").asLong()).isEqualTo(banana);
        assertThat(again.json().get("hits").asInt()).isEqualTo(2);
    }

    @Test
    void rejectsAliasesThatCannotWork() {
        long theirs = fx.food("theirs", null, null, otherUser, 100, 1, 1, 1, "{}");

        assertThat(api.post("/foods/aliases", alias("x", theirs, user)).status()).isEqualTo(404);
        assertThat(api.post("/foods/aliases", alias("x", 987654321L, user)).status()).isEqualTo(404);
        assertThat(api.post("/foods/aliases", alias("x", banana, 987654321L)).status()).isEqualTo(404);
        assertThat(api.post("/foods/aliases", alias("  ", banana, user)).status()).isEqualTo(400);
        assertThat(api.post("/foods/aliases", alias("!!!", banana, user)).status()).isEqualTo(400);
        assertThat(api.post("/foods/aliases", UUID.randomUUID().toString(), "{}").status()).isEqualTo(400);
    }
}
