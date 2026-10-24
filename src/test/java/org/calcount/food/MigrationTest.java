package org.calcount.food;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class MigrationTest {

    @Autowired
    JdbcClient jdbc;

    @Test
    void createsAllTables() {
        List<String> tables = jdbc.sql("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = 'public' AND table_type = 'BASE TABLE'""")
                .query(String.class).list();
        assertThat(tables).contains("users", "user_identities", "foods", "food_names", "food_aliases",
                "recipe_ingredients", "recipe_drafts", "food_submissions", "meal_entries",
                "llm_usage_daily", "idempotency_keys", "replies_sent");
    }

    @Test
    void normNameStripsAccentsAndCase() {
        assertThat(norm("  Plátano   MADURO ")).isEqualTo("platano maduro");
    }

    @Test
    void normNameMapsYoToYe() {
        assertThat(norm("Свёкла")).isEqualTo("свекла");
    }

    @Test
    void normNameKeepsShortI() {
        assertThat(norm("Йогурт")).isEqualTo("йогурт");
    }

    private String norm(String text) {
        return jdbc.sql("SELECT norm_name(:t)").param("t", text).query(String.class).single();
    }
}
