package org.calcount.food;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.calcount.food.domain.AppUser;
import org.calcount.food.domain.Food;
import org.calcount.food.domain.FoodKind;
import org.calcount.food.domain.FoodName;
import org.calcount.food.domain.Language;
import org.calcount.food.domain.LlmUsageDaily;
import org.calcount.food.domain.MealEntry;
import org.calcount.food.domain.Source;
import org.calcount.food.domain.UserIdentity;
import org.calcount.food.domain.Verification;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/** Entities against the real schema; ddl-auto=validate already checked the tables at startup. */
@IntegrationTest
@Transactional
class EntityMappingTest {

    @Autowired
    EntityManager em;

    @Autowired
    JdbcClient jdbc;

    private AppUser user() {
        AppUser user = new AppUser("Europe/Madrid", Language.ES, "ES");
        em.persist(user);
        em.flush();
        return user;
    }

    private Food banana() {
        Food food = new Food(FoodKind.PRODUCT, "banana", new BigDecimal("89.0"), new BigDecimal("1.1"),
                new BigDecimal("0.3"), new BigDecimal("22.8"), Source.REFERENCE);
        food.setCountries(new String[] {"ES", "PT"});
        em.persist(food);
        em.flush();
        return food;
    }

    @Test
    void userGetsAnIdentityAndDefaults() {
        AppUser user = user();
        assertThat(user.getId()).isNotNull();
        UserIdentity identity = new UserIdentity("telegram", "123456789", user.getId());
        em.persist(identity);
        em.flush();
        em.clear();

        AppUser loaded = em.find(AppUser.class, user.getId());
        assertThat(loaded.getLanguage()).isEqualTo(Language.ES);
        assertThat(loaded.getCountry()).isEqualTo("ES");
        assertThat(loaded.isShareOff()).isFalse();
        assertThat(loaded.getCreatedAt()).isNotNull();
        UserIdentity found = em.find(UserIdentity.class, new UserIdentity.Id("telegram", "123456789"));
        assertThat(found.getUserId()).isEqualTo(user.getId());
    }

    @Test
    void foodStoresEnumsAsLowercaseText() {
        Food food = banana();
        em.clear();

        assertThat(jdbc.sql("SELECT source FROM foods WHERE id = :id").param("id", food.getId())
                .query(String.class).single()).isEqualTo("reference");
        assertThat(jdbc.sql("SELECT verification FROM foods WHERE id = :id").param("id", food.getId())
                .query(String.class).single()).isEqualTo("verified");
        Food loaded = em.find(Food.class, food.getId());
        assertThat(loaded.getSource()).isEqualTo(Source.REFERENCE);
        assertThat(loaded.getVerification()).isEqualTo(Verification.VERIFIED);
        assertThat(loaded.getCountries()).containsExactly("ES", "PT");
        assertThat(loaded.getKcal100g()).isEqualByComparingTo("89.0");
        assertThat(loaded.getUpdatedAt()).isNotNull();
    }

    @Test
    void foodNamesKeepTheirLanguageAndGenerateTsv() {
        Food food = banana();
        em.persist(new FoodName(food.getId(), Language.ES, "Plátano"));
        em.persist(new FoodName(food.getId(), Language.RU, "Банан"));
        em.flush();
        em.clear();

        assertThat(em.find(FoodName.class, new FoodName.Id(food.getId(), Language.RU, "Банан"))).isNotNull();
        Integer matches = jdbc.sql("""
                SELECT count(*) FROM food_names
                WHERE tsv @@ plainto_tsquery('spanish', norm_name('platano'))""")
                .query(Integer.class).single();
        assertThat(matches).isEqualTo(1);
    }

    @Test
    void databaseRejectsMacrosOverOneHundredGrams() {
        Food bad = new Food(FoodKind.PRODUCT, "garbage", new BigDecimal("100.0"), new BigDecimal("60.0"),
                new BigDecimal("40.0"), new BigDecimal("30.0"), Source.MANUAL);
        assertThatThrownBy(() -> {
            em.persist(bad);
            em.flush();
        }).hasMessageContaining("foods_macros_sane");
    }

    @Test
    void mealEntryKeepsItsNutrientSnapshot() {
        AppUser user = user();
        Food food = banana();
        MealEntry entry = new MealEntry(user.getId(), food.getId(), java.util.UUID.randomUUID(), 0,
                "banana 150 grams", "Banana", new BigDecimal("150.0"), new BigDecimal("133.5"),
                new BigDecimal("1.6"), new BigDecimal("0.5"), new BigDecimal("34.3"), Source.REFERENCE,
                LocalDate.of(2026, 10, 24));
        em.persist(entry);
        em.flush();
        em.clear();

        MealEntry loaded = em.find(MealEntry.class, entry.getId());
        assertThat(loaded.getKcal()).isEqualByComparingTo("133.5");
        assertThat(loaded.getLocalDate()).isEqualTo(LocalDate.of(2026, 10, 24));
        assertThat(loaded.getDeletedAt()).isNull();
        assertThat(loaded.getCreatedAt()).isNotNull();
        assertThat(loaded.getEatenAt()).isNotNull();
    }

    @Test
    void usageRowsUseACompositeKey() {
        AppUser user = user();
        jdbc.sql("INSERT INTO llm_usage_daily (user_id, usage_date, model, requests, input_tokens) "
                        + "VALUES (:u, DATE '2026-10-24', 'claude-haiku-5-5', 1, 1200)")
                .param("u", user.getId()).update();

        LlmUsageDaily usage = em.find(LlmUsageDaily.class,
                new LlmUsageDaily.Id(user.getId(), LocalDate.of(2026, 10, 24), "claude-haiku-5-5"));
        assertThat(usage.getInputTokens()).isEqualTo(1200L);
        assertThat(usage.getRequests()).isEqualTo(1);
    }
}
