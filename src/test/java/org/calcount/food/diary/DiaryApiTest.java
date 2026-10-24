package org.calcount.food.diary;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.ZoneId;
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
class DiaryApiTest {

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcClient jdbc;

    ApiClient api;
    Fixtures fx;
    long user;
    long otherUser;
    long banana;

    @BeforeEach
    void data() {
        api = new ApiClient(port);
        fx = new Fixtures(jdbc);
        fx.clearCatalogue();
        user = fx.user("Europe/Madrid", "es", "ES");
        otherUser = fx.user("Europe/Moscow", "ru", "RU");
        banana = fx.food("banana", 89, 1.1, 0.3, 22.8);
    }

    @AfterEach
    void cleanUp() {
        fx.clearCatalogue();
    }

    private static String item(int index, Long foodId, String name, double grams, double kcal, String source) {
        return """
                {"itemIndex":%d,"foodId":%s,"rawText":"%s","displayName":"%s","grams":%s,"source":"%s",
                 "kcal":%s,"protein":1.6,"fat":0.5,"carbs":34.3}""".formatted(index, foodId, name, name, grams,
                source, kcal);
    }

    private String request(UUID requestId, long userId, String... items) {
        return """
                {"requestId":"%s","userId":%d,"items":[%s]}""".formatted(requestId, userId, String.join(",", items));
    }

    private ApiClient.Response record(long userId, String... items) {
        UUID id = UUID.randomUUID();
        return api.post("/entries", id.toString(), request(id, userId, items));
    }

    private long rows(String where) {
        return jdbc.sql("SELECT count(*) FROM meal_entries WHERE " + where).query(Long.class).single();
    }

    private String today(String zone) {
        return LocalDate.now(ZoneId.of(zone)).toString();
    }

    @Test
    void recordsABatchAndReturnsIdsAndDayTotals() {
        var response = record(user, item(0, banana, "banana", 150, 133.5, "reference"),
                item(1, null, "coffee", 200, 58, "llm_estimate"));

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        var body = response.json();
        assertThat(body.get("entries")).hasSize(2);
        assertThat(body.get("entries").get(0).get("itemIndex").asInt()).isZero();
        assertThat(body.get("entries").get(0).get("entryId").asLong()).isPositive();
        var totals = body.get("dayTotals");
        assertThat(totals.get("date").asString()).isEqualTo(today("Europe/Madrid"));
        assertThat(totals.get("entries").asInt()).isEqualTo(2);
        assertThat(totals.get("kcal").asDouble()).isEqualTo(191.5);
        assertThat(totals.get("protein").asDouble()).isEqualTo(3.2);
        assertThat(rows("user_id = " + user + " AND food_id IS NULL AND source = 'llm_estimate'")).isEqualTo(1);
    }

    @Test
    void aRepeatWithTheSameKeyReturnsTheSameIdsWithoutNewRows() {
        UUID id = UUID.randomUUID();
        String body = request(id, user, item(0, banana, "banana", 150, 133.5, "reference"));
        var first = api.post("/entries", id.toString(), body);
        var second = api.post("/entries", id.toString(), body);

        assertThat(second.json()).isEqualTo(first.json());
        assertThat(rows("request_id = '" + id + "'")).isEqualTo(1);
    }

    @Test
    void theRequestIdAndItemIndexGuardEvenWithAnotherKey() {
        UUID id = UUID.randomUUID();
        String body = request(id, user, item(0, banana, "banana", 150, 133.5, "reference"));
        var first = api.post("/entries", "key-a-" + id, body);
        var second = api.post("/entries", "key-b-" + id, body);

        assertThat(second.json().get("entries")).isEqualTo(first.json().get("entries"));
        assertThat(rows("request_id = '" + id + "'")).isEqualTo(1);
    }

    @Test
    void theLocalDateFollowsTheUsersTimeZone() {
        for (String zone : new String[] {"Pacific/Kiritimati", "Pacific/Pago_Pago"}) {
            long u = fx.user(zone, "en", null);
            var totals = record(u, item(0, banana, "banana", 100, 89, "reference")).json().get("dayTotals");
            assertThat(totals.get("date").asString()).as(zone).isEqualTo(today(zone));
        }
    }

    @Test
    void rejectsInvalidBatches() {
        assertThat(record(user).status()).as("empty").isEqualTo(400);
        assertThat(record(user, item(0, banana, "banana", 0, 1, "reference")).status()).as("zero grams").isEqualTo(400);
        assertThat(record(user, item(0, banana, "banana", 5001, 1, "reference")).status()).as("heavy").isEqualTo(400);
        assertThat(record(user, item(0, banana, "banana", 100, -1, "reference")).status()).as("kcal").isEqualTo(400);
        assertThat(record(user, item(0, banana, "banana", 100, 1, "bogus")).status()).as("source").isEqualTo(400);
        assertThat(record(user, item(0, banana, "banana", 100, 1, "reference"),
                item(0, banana, "banana", 100, 1, "reference")).status()).as("duplicate index").isEqualTo(400);
        assertThat(record(user, "{\"itemIndex\":0,\"grams\":100,\"source\":\"manual\"}").status()).as("fields")
                .isEqualTo(400);
    }

    @Test
    void rejectsUnknownUsersAndFoodsThatAreNotTheirs() {
        long theirs = fx.food("theirs", null, null, otherUser, 100, 1, 1, 1, "{}");

        assertThat(record(987654321L, item(0, banana, "banana", 100, 89, "reference")).status()).isEqualTo(404);
        assertThat(record(user, item(0, 987654321L, "x", 100, 89, "reference")).status()).isEqualTo(404);
        assertThat(record(user, item(0, theirs, "x", 100, 89, "reference")).status()).isEqualTo(404);
        assertThat(rows("user_id = " + user)).isZero();
    }

    private long firstEntryId(ApiClient.Response response) {
        return response.json().get("entries").get(0).get("entryId").asLong();
    }

    @Test
    void patchRescalesTheNutrientsProportionally() {
        long id = firstEntryId(record(user, item(0, banana, "banana", 150, 133.5, "reference")));
        var response = api.patch("/entries/" + id, "{\"userId\":" + user + ",\"grams\":300}");

        assertThat(response.status()).as(response.body()).isEqualTo(200);
        var entry = response.json().get("entry");
        assertThat(entry.get("grams").asDouble()).isEqualTo(300.0);
        assertThat(entry.get("kcal").asDouble()).isEqualTo(267.0);
        assertThat(entry.get("protein").asDouble()).isEqualTo(3.2);
        assertThat(entry.get("carbs").asDouble()).isEqualTo(68.6);
        assertThat(response.json().get("dayTotals").get("kcal").asDouble()).isEqualTo(267.0);
    }

    @Test
    void patchRepeatsAreHarmless() {
        long id = firstEntryId(record(user, item(0, banana, "banana", 150, 133.5, "reference")));
        String body = "{\"userId\":" + user + ",\"grams\":300}";
        var first = api.patch("/entries/" + id, "tg:1:2", body);
        var replay = api.patch("/entries/" + id, "tg:1:2", body);
        var again = api.patch("/entries/" + id, "tg:1:3", body);

        assertThat(replay.json()).isEqualTo(first.json());
        assertThat(again.json().get("entry").get("kcal").asDouble()).isEqualTo(267.0);
    }

    @Test
    void patchRejectsOtherUsersDeletedEntriesAndBadWeights() {
        long id = firstEntryId(record(user, item(0, banana, "banana", 150, 133.5, "reference")));

        assertThat(api.patch("/entries/" + id, "{\"userId\":" + otherUser + ",\"grams\":200}").status())
                .isEqualTo(404);
        assertThat(api.patch("/entries/987654321", "{\"userId\":" + user + ",\"grams\":200}").status())
                .isEqualTo(404);
        assertThat(api.patch("/entries/" + id, "{\"userId\":" + user + ",\"grams\":0}").status()).isEqualTo(400);
        assertThat(api.patch("/entries/" + id, "{\"userId\":" + user + ",\"grams\":5001}").status()).isEqualTo(400);

        api.delete("/entries/" + id + "?userId=" + user);
        assertThat(api.patch("/entries/" + id, "{\"userId\":" + user + ",\"grams\":200}").status()).isEqualTo(404);
    }

    @Test
    void deleteIsASoftDeleteAndRepeatsReturnNoContent() {
        long id = firstEntryId(record(user, item(0, banana, "banana", 150, 133.5, "reference")));

        assertThat(api.delete("/entries/" + id + "?userId=" + user).status()).isEqualTo(204);
        assertThat(api.delete("/entries/" + id + "?userId=" + user).status()).isEqualTo(204);
        assertThat(api.delete("/entries/987654321?userId=" + user).status()).isEqualTo(204);
        assertThat(rows("id = " + id + " AND deleted_at IS NOT NULL")).isEqualTo(1);
    }

    @Test
    void deleteLeavesOtherUsersEntriesAlone() {
        long id = firstEntryId(record(user, item(0, banana, "banana", 150, 133.5, "reference")));

        assertThat(api.delete("/entries/" + id + "?userId=" + otherUser).status()).isEqualTo(204);
        assertThat(rows("id = " + id + " AND deleted_at IS NULL")).isEqualTo(1);
    }

    @Test
    void undoDeletesTheLastEntryOncePerKey() {
        long first = firstEntryId(record(user, item(0, banana, "banana", 100, 89, "reference")));
        long second = firstEntryId(record(user, item(0, banana, "banana", 200, 178, "reference")));

        var undo = api.post("/entries/undo?userId=" + user, "tg:9:1", "");
        assertThat(undo.status()).as(undo.body()).isEqualTo(200);
        assertThat(undo.json().get("entry").get("id").asLong()).isEqualTo(second);
        assertThat(undo.json().get("dayTotals").get("kcal").asDouble()).isEqualTo(89.0);

        // The same /undo message delivered again undoes nothing more.
        var replay = api.post("/entries/undo?userId=" + user, "tg:9:1", "");
        assertThat(replay.json().get("entry").get("id").asLong()).isEqualTo(second);
        assertThat(rows("id = " + first + " AND deleted_at IS NULL")).isEqualTo(1);

        // A second /undo message undoes the next entry.
        var next = api.post("/entries/undo?userId=" + user, "tg:9:2", "");
        assertThat(next.json().get("entry").get("id").asLong()).isEqualTo(first);

        assertThat(api.post("/entries/undo?userId=" + user, "tg:9:3", "").status()).isEqualTo(404);
    }

    @Test
    void statsDayListsLiveEntriesAndTotals() {
        long a = firstEntryId(record(user, item(0, banana, "banana", 150, 133.5, "reference")));
        record(user, item(0, null, "coffee", 200, 58, "llm_estimate"));
        long gone = firstEntryId(record(user, item(0, banana, "banana", 100, 89, "reference")));
        api.delete("/entries/" + gone + "?userId=" + user);
        fx.entry(user, banana, "yesterday", 100, 500, LocalDate.now(ZoneId.of("Europe/Madrid")).minusDays(1).toString());

        var response = api.get("/stats/day?userId=" + user);

        assertThat(response.status()).isEqualTo(200);
        var day = response.json();
        assertThat(day.get("date").asString()).isEqualTo(today("Europe/Madrid"));
        assertThat(day.get("entries")).hasSize(2);
        assertThat(day.get("entries").get(0).get("id").asLong()).isEqualTo(a);
        assertThat(day.get("entries").get(0).get("displayName").asString()).isEqualTo("banana");
        assertThat(day.get("entries").get(1).get("source").asString()).isEqualTo("llm_estimate");
        assertThat(day.get("totals").get("entries").asInt()).isEqualTo(2);
        assertThat(day.get("totals").get("kcal").asDouble()).isEqualTo(191.5);
    }

    @Test
    void statsDayTakesAnExplicitDate() {
        fx.entry(user, banana, "old", 100, 500, "2026-01-05");

        var day = api.get("/stats/day?userId=" + user + "&date=2026-01-05").json();

        assertThat(day.get("entries")).hasSize(1);
        assertThat(day.get("totals").get("kcal").asDouble()).isEqualTo(500.0);
        var empty = api.get("/stats/day?userId=" + user + "&date=2026-01-06").json();
        assertThat(empty.get("entries")).isEmpty();
        assertThat(empty.get("totals").get("entries").asInt()).isZero();
        assertThat(empty.get("totals").get("kcal").asDouble()).isZero();
    }

    @Test
    void statsRangeFillsDaysWithoutEntries() {
        fx.entry(user, banana, "a", 100, 500, "2026-01-05");
        fx.entry(user, banana, "b", 100, 250, "2026-01-05");
        fx.entry(user, banana, "c", 100, 100, "2026-01-07");
        fx.softDelete(fx.entry(user, banana, "d", 100, 900, "2026-01-07"));

        var response = api.get("/stats/range?userId=" + user + "&from=2026-01-04&to=2026-01-07");

        assertThat(response.status()).isEqualTo(200);
        JsonNode days = response.json();
        assertThat(days).hasSize(4);
        assertThat(days.get(0).get("date").asString()).isEqualTo("2026-01-04");
        assertThat(days.get(0).get("entries").asInt()).isZero();
        assertThat(days.get(1).get("entries").asInt()).isEqualTo(2);
        assertThat(days.get(1).get("kcal").asDouble()).isEqualTo(750.0);
        assertThat(days.get(2).get("kcal").asDouble()).isZero();
        assertThat(days.get(3).get("kcal").asDouble()).isEqualTo(100.0);
    }

    @Test
    void statsRejectBadInput() {
        assertThat(api.get("/stats/range?userId=" + user + "&from=2026-01-07&to=2026-01-04").status()).isEqualTo(400);
        assertThat(api.get("/stats/range?userId=" + user + "&from=2020-01-01&to=2026-01-01").status()).isEqualTo(400);
        assertThat(api.get("/stats/day?userId=987654321").status()).isEqualTo(404);
        assertThat(api.get("/stats/range?userId=987654321&from=2026-01-01&to=2026-01-02").status()).isEqualTo(404);
    }
}
