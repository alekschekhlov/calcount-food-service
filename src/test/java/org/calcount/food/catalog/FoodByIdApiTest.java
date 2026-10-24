package org.calcount.food.catalog;

import static org.assertj.core.api.Assertions.assertThat;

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
class FoodByIdApiTest {

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcClient jdbc;

    ApiClient api;
    Fixtures fx;
    long esUser;
    long otherUser;
    long yogurt;

    @BeforeEach
    void data() {
        api = new ApiClient(port);
        fx = new Fixtures(jdbc);
        fx.clearCatalogue();
        esUser = fx.user("Europe/Madrid", "es", "ES");
        otherUser = fx.user("Europe/Moscow", "ru", "RU");
        yogurt = fx.food("natural yogurt", "Hacendado", "8410000000000", null, 61, 3.5, 3.3, 4.7, "{}");
        fx.name(yogurt, "es", "Yogur natural");
        fx.name(yogurt, "en", "Natural yogurt");
    }

    @AfterEach
    void cleanUp() {
        fx.clearCatalogue();
    }

    @Test
    void returnsASharedFoodWithItsNameInTheUsersLanguage() {
        var response = api.get("/foods/" + yogurt + "?userId=" + esUser);

        assertThat(response.status()).isEqualTo(200);
        var food = response.json();
        assertThat(food.get("id").asLong()).isEqualTo(yogurt);
        assertThat(food.get("name").asString()).isEqualTo("Yogur natural");
        assertThat(food.get("brand").asString()).isEqualTo("Hacendado");
        assertThat(food.get("per100g").get("kcal").asDouble()).isEqualTo(61.0);
        assertThat(food.get("matchType").asString()).isEqualTo("direct");
    }

    @Test
    void anExplicitLanguageWins() {
        var food = api.get("/foods/" + yogurt + "?userId=" + esUser + "&lang=en").json();

        assertThat(food.get("name").asString()).isEqualTo("Natural yogurt");
    }

    @Test
    void aUserSeesTheirOwnPersonalFoodButNotSomeoneElses() {
        long mine = fx.food("my bread", null, null, esUser, 250, 8, 2, 48, "{}");

        assertThat(api.get("/foods/" + mine + "?userId=" + esUser).status()).isEqualTo(200);
        var hidden = api.get("/foods/" + mine + "?userId=" + otherUser);
        assertThat(hidden.status()).isEqualTo(404);
        assertThat(hidden.contentType()).contains("application/problem+json");
    }

    @Test
    void rejectsUnknownFoodsUsersAndBadInput() {
        assertThat(api.get("/foods/987654321?userId=" + esUser).status()).isEqualTo(404);
        assertThat(api.get("/foods/" + yogurt + "?userId=987654321").status()).isEqualTo(404);
        assertThat(api.get("/foods/" + yogurt + "?userId=" + esUser + "&lang=de").status()).isEqualTo(400);
        assertThat(api.get("/foods/not-a-number?userId=" + esUser).status()).isEqualTo(400);
    }

    @Test
    void doesNotShadowTheOtherFoodsEndpoints() {
        assertThat(api.get("/foods/search?q=yogur&userId=" + esUser + "&lang=es").status()).isEqualTo(200);
    }
}
