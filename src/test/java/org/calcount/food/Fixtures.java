package org.calcount.food;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Direct-SQL test data, so API tests do not depend on the code under test to set up. */
public class Fixtures {

    private final JdbcClient jdbc;

    public Fixtures(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** The search and diary tests share one database: start from an empty food catalogue. */
    public void clearCatalogue() {
        jdbc.sql("DELETE FROM meal_entries").update();
        jdbc.sql("DELETE FROM food_aliases").update();
        jdbc.sql("DELETE FROM foods").update();
    }

    public long user(String timezone, String language, String country) {
        return jdbc.sql("""
                INSERT INTO users (timezone, language, country) VALUES (:tz, :lang, :country) RETURNING id""")
                .param("tz", timezone).param("lang", language).param("country", country)
                .query(Long.class).single();
    }

    public long food(String canonicalName, double kcal, double protein, double fat, double carbs) {
        return food(canonicalName, null, null, null, kcal, protein, fat, carbs, "{}");
    }

    public long food(String canonicalName, String brand, String barcode, Long ownerUserId, double kcal,
            double protein, double fat, double carbs, String countries) {
        return jdbc.sql("""
                INSERT INTO foods (kind, canonical_name, brand, barcode, owner_user_id, kcal_100g, protein_100g,
                                   fat_100g, carbs_100g, source, countries)
                VALUES ('product', :name, :brand, :barcode, :owner, :kcal, :p, :f, :c, 'reference',
                        CAST(:countries AS text[]))
                RETURNING id""")
                .param("name", canonicalName).param("brand", brand).param("barcode", barcode)
                .param("owner", ownerUserId).param("kcal", kcal).param("p", protein).param("f", fat)
                .param("c", carbs).param("countries", countries)
                .query(Long.class).single();
    }

    public void name(long foodId, String lang, String name) {
        jdbc.sql("INSERT INTO food_names (food_id, lang, name) VALUES (:id, :lang, :name)")
                .param("id", foodId).param("lang", lang).param("name", name).update();
    }

    public void alias(String alias, long foodId, Long ownerUserId) {
        jdbc.sql("INSERT INTO food_aliases (alias, food_id, owner_user_id) VALUES (norm_name(:a), :f, :o)")
                .param("a", alias).param("f", foodId).param("o", ownerUserId).update();
    }

    public long entry(long userId, Long foodId, String displayName, double grams, double kcal, String localDate) {
        return jdbc.sql("""
                INSERT INTO meal_entries (user_id, food_id, request_id, item_index, raw_text, display_name, grams,
                                          kcal, protein, fat, carbs, source, local_date)
                VALUES (:u, :food, :req, 0, :name, :name, :grams, :kcal, 0, 0, 0, 'reference', CAST(:date AS date))
                RETURNING id""")
                .param("u", userId).param("food", foodId).param("req", UUID.randomUUID())
                .param("name", displayName).param("grams", grams).param("kcal", kcal).param("date", localDate)
                .query(Long.class).single();
    }

    public void softDelete(long entryId) {
        jdbc.sql("UPDATE meal_entries SET deleted_at = now() WHERE id = :id").param("id", entryId).update();
    }
}
