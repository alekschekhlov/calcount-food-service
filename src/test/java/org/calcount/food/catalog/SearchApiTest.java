package org.calcount.food.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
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
class SearchApiTest {

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcClient jdbc;

    ApiClient api;
    Fixtures fx;
    long esUser;
    long ruUser;
    long banana;
    long beet;

    @BeforeEach
    void data() {
        api = new ApiClient(port);
        fx = new Fixtures(jdbc);
        fx.clearCatalogue();
        esUser = fx.user("Europe/Madrid", "es", "ES");
        ruUser = fx.user("Europe/Moscow", "ru", "RU");
        banana = fx.food("banana", 89, 1.1, 0.3, 22.8);
        fx.name(banana, "en", "Banana");
        fx.name(banana, "es", "Plátano");
        fx.name(banana, "ru", "Банан");
        beet = fx.food("beet", 43, 1.6, 0.2, 9.6);
        fx.name(beet, "en", "Beet");
        fx.name(beet, "ru", "Свёкла");
    }

    private JsonNode search(long userId, String q, String lang, String country) {
        var response = api.get("/foods/search?q=" + encode(q) + "&userId=" + userId + "&lang=" + lang
                + (country == null ? "" : "&country=" + country));
        assertThat(response.status()).as(response.body()).isEqualTo(200);
        return response.json();
    }

    private static String encode(String text) {
        return java.net.URLEncoder.encode(text, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static List<Long> ids(JsonNode candidates) {
        List<Long> ids = new ArrayList<>();
        candidates.forEach(c -> ids.add(c.get("id").asLong()));
        return ids;
    }

    @AfterEach
    void cleanUp() {
        fx.clearCatalogue();
    }

    @Test
    void fullTextFindsAPluralInTheUsersLanguage() {
        var found = search(esUser, "bananas", "en", "ES");

        assertThat(ids(found)).containsExactly(banana);
        var first = found.get(0);
        assertThat(first.get("matchType").asString()).isEqualTo("fts");
        assertThat(first.get("name").asString()).isEqualTo("Banana");
        assertThat(first.get("per100g").get("kcal").asDouble()).isEqualTo(89.0);
        assertThat(first.get("per100g").get("carbs").asDouble()).isEqualTo(22.8);
        assertThat(first.get("score").asDouble()).isPositive();
    }

    @Test
    void trigramsCatchATypo() {
        var found = search(esUser, "bonana", "en", "ES");

        assertThat(ids(found)).containsExactly(banana);
        assertThat(found.get(0).get("matchType").asString()).isEqualTo("trigram");
    }

    @Test
    void russianYoMatchesWithAndWithoutTheDiaeresis() {
        assertThat(ids(search(ruUser, "свёкла", "ru", "RU"))).containsExactly(beet);
        assertThat(ids(search(ruUser, "свекла", "ru", "RU"))).containsExactly(beet);
        assertThat(search(ruUser, "свёкла", "ru", "RU").get(0).get("name").asString()).isEqualTo("Свёкла");
    }

    @Test
    void spanishWithoutAccentsFindsTheAccentedName() {
        var found = search(esUser, "platano", "es", "ES");

        assertThat(ids(found)).containsExactly(banana);
        assertThat(found.get(0).get("name").asString()).isEqualTo("Plátano");
    }

    @Test
    void fallsBackToEnglishNamesWhenTheUsersLanguageFindsLittle() {
        // beet has no Spanish name: the Spanish search finds nothing, English fills in.
        var found = search(esUser, "beet", "es", "ES");

        assertThat(ids(found)).containsExactly(beet);
        assertThat(found.get(0).get("name").asString()).isEqualTo("Beet");
    }

    @Test
    void anAliasIsAnExactMatchAndStopsTheCascade() {
        fx.alias("бананчик", banana, null);
        var found = search(ruUser, "Бананчик", "ru", "RU");

        assertThat(found).hasSize(1);
        assertThat(found.get(0).get("matchType").asString()).isEqualTo("alias");
        assertThat(found.get(0).get("score").asDouble()).isEqualTo(1.0);
        assertThat(found.get(0).get("id").asLong()).isEqualTo(banana);
    }

    @Test
    void theUsersOwnAliasWinsOverASharedOne() {
        fx.alias("my snack", beet, null);
        fx.alias("my snack", banana, ruUser);

        assertThat(ids(search(ruUser, "my snack", "en", "RU"))).containsExactly(banana);
        assertThat(ids(search(esUser, "my snack", "en", "ES"))).containsExactly(beet);
    }

    @Test
    void productsSoldInTheUsersCountryRankFirst() {
        long spanish = fx.food("greek yogurt", "Hacendado", null, null, 97, 9, 5, 4, "{ES}");
        long american = fx.food("greek yogurt", "Chobani", null, null, 59, 10, 0.4, 3.6, "{US}");
        fx.name(spanish, "en", "Greek yogurt");
        fx.name(american, "en", "Greek yogurt");

        assertThat(ids(search(esUser, "greek yogurt", "en", "ES"))).containsExactly(spanish, american);
        assertThat(ids(search(esUser, "greek yogurt", "en", "US"))).containsExactly(american, spanish);
    }

    @Test
    void anotherUsersPersonalFoodsAreInvisible() {
        long mine = fx.food("syrniki", null, null, ruUser, 220, 14, 9, 20, "{}");
        fx.name(mine, "en", "Syrniki");

        assertThat(ids(search(ruUser, "syrniki", "en", "RU"))).containsExactly(mine);
        assertThat(search(esUser, "syrniki", "en", "ES")).isEmpty();
    }

    @Test
    void aPersonalCopyHidesTheSharedRecordOfTheSameBarcode() {
        long shared = fx.food("oat drink", "Alpro", "5411188119098", null, 45, 0.4, 1.5, 6.6, "{}");
        long personal = fx.food("oat drink", "Alpro", "5411188119098", ruUser, 50, 0.5, 1.6, 7, "{}");
        fx.name(shared, "en", "Oat drink");
        fx.name(personal, "en", "Oat drink");

        assertThat(ids(search(ruUser, "oat drink", "en", "RU"))).containsExactly(personal);
        assertThat(ids(search(esUser, "oat drink", "en", "ES"))).containsExactly(shared);
    }

    @Test
    void whenFullTextFindsEnoughTheTrigramStepIsSkipped() {
        for (String variety : List.of("fuji", "gala", "pink lady")) {
            long id = fx.food("apple " + variety, 52, 0.3, 0.2, 14);
            fx.name(id, "en", "Apple " + variety);
        }
        fx.name(fx.food("applesauce", 42, 0.2, 0.1, 11), "en", "Applesauce");

        var found = search(esUser, "apple", "en", "ES");
        assertThat(found).hasSize(3);
        found.forEach(c -> assertThat(c.get("matchType").asString()).isEqualTo("fts"));
    }

    @Test
    void aFoodFoundByBothStepsAppearsOnce() {
        // One full-text hit (fewer than 3), so trigram runs too and finds the same food.
        var found = search(esUser, "banana", "en", "ES");

        assertThat(ids(found)).containsExactly(banana);
        assertThat(found.get(0).get("matchType").asString()).isEqualTo("fts");
    }

    @Test
    void fullTextHitsComeBeforeTrigramHits() {
        // Two full-text hits (fewer than 3), so the trigram step runs and adds the near miss.
        long bananaBread = fx.food("banana bread", 326, 6, 11, 52);
        fx.name(bananaBread, "en", "Banana bread");
        long banano = fx.food("banano", 90, 1, 0.3, 23);
        fx.name(banano, "en", "Banano");

        var found = search(esUser, "banana", "en", "ES");
        List<String> types = new ArrayList<>();
        found.forEach(c -> types.add(c.get("matchType").asString()));
        assertThat(types).containsExactly("fts", "fts", "trigram");
        assertThat(ids(found).get(2)).isEqualTo(banano);
    }

    @Test
    void limitCutsTheResult() {
        for (int i = 0; i < 4; i++) {
            long id = fx.food("pear " + i, 57, 0.4, 0.1, 15);
            fx.name(id, "en", "Pear " + i);
        }

        assertThat(search(esUser, "pear", "en", "ES")).hasSize(4);
        var limited = api.get("/foods/search?q=pear&userId=" + esUser + "&lang=en&limit=2");
        assertThat(limited.json()).hasSize(2);
    }

    @Test
    void nothingFoundIsAnEmptyList() {
        assertThat(search(esUser, "xylophone", "en", "ES")).isEmpty();
    }

    @Test
    void rejectsBadRequests() {
        assertThat(api.get("/foods/search?q=&userId=" + esUser + "&lang=en").status()).isEqualTo(400);
        assertThat(api.get("/foods/search?q=a&userId=" + esUser + "&lang=de").status()).isEqualTo(400);
        assertThat(api.get("/foods/search?q=a&userId=" + esUser + "&lang=en&country=esp").status()).isEqualTo(400);
        assertThat(api.get("/foods/search?q=a&userId=" + esUser + "&lang=en&limit=0").status()).isEqualTo(400);
        assertThat(api.get("/foods/search?q=a&userId=" + esUser + "&lang=en&limit=99").status()).isEqualTo(400);
        assertThat(api.get("/foods/search?q=a&userId=987654321&lang=en").status()).isEqualTo(404);
    }
}
