package org.calcount.food.diary;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.calcount.food.domain.MealEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Diary rows. The insert and the sums are native SQL: the insert needs {@code ON CONFLICT ... RETURNING}
 * and the user's time zone, the sums run in the database instead of loading entries. Derived queries
 * all filter {@code deleted_at IS NULL}, so soft-deleted entries stay invisible.
 */
interface MealEntryRepository extends JpaRepository<MealEntry, Long> {

    /**
     * Idempotent insert: UNIQUE (request_id, item_index) turns a repeat into a no-op update, which
     * makes RETURNING hand back the existing id (a plain DO NOTHING returns no row). local_date is
     * "today" in the user's time zone; a user without a zone counts as UTC. If the user does not
     * exist the SELECT yields no row and the result is null.
     *
     * @return the id of the new or already existing entry
     */
    @Query(nativeQuery = true, value = """
            INSERT INTO meal_entries (user_id, food_id, request_id, item_index, raw_text, display_name, grams,
                                      pieces, kcal, protein, fat, carbs, source, local_date)
            SELECT :userId, CAST(:foodId AS bigint), :requestId, CAST(:itemIndex AS smallint), :rawText,
                   :displayName, :grams, CAST(:pieces AS numeric), :kcal, :protein, :fat, :carbs, :source,
                   CAST((now() AT TIME ZONE coalesce(u.timezone, 'UTC')) AS date)
            FROM users u WHERE u.id = :userId
            ON CONFLICT ON CONSTRAINT meal_entries_idem_uq DO UPDATE SET request_id = EXCLUDED.request_id
            RETURNING id""")
    Long insert(@Param("userId") long userId, @Param("foodId") Long foodId, @Param("requestId") UUID requestId,
            @Param("itemIndex") int itemIndex, @Param("rawText") String rawText,
            @Param("displayName") String displayName, @Param("grams") java.math.BigDecimal grams,
            @Param("pieces") java.math.BigDecimal pieces, @Param("kcal") java.math.BigDecimal kcal,
            @Param("protein") java.math.BigDecimal protein, @Param("fat") java.math.BigDecimal fat,
            @Param("carbs") java.math.BigDecimal carbs, @Param("source") String source);

    /** A live entry of this user; empty for a missing, deleted or foreign entry. */
    Optional<MealEntry> findByIdAndUserIdAndDeletedAtIsNull(long id, long userId);

    /** The user's latest live entry (what /undo removes). */
    Optional<MealEntry> findFirstByUserIdAndDeletedAtIsNullOrderByIdDesc(long userId);

    /** Live entries of one day in the order they were logged. */
    List<MealEntry> findByUserIdAndLocalDateAndDeletedAtIsNullOrderByIdAsc(long userId, LocalDate localDate);

    /** Sums of live entries of one day; kcal and macros are zero, not null, for an empty day. */
    @Query(nativeQuery = true, value = """
            SELECT count(*) AS "entries", COALESCE(sum(kcal), 0) AS "kcal", COALESCE(sum(protein), 0) AS "protein",
                   COALESCE(sum(fat), 0) AS "fat", COALESCE(sum(carbs), 0) AS "carbs"
            FROM meal_entries
            WHERE user_id = :userId AND local_date = :date AND deleted_at IS NULL""")
    TotalsView totals(@Param("userId") long userId, @Param("date") LocalDate date);

    /** One row per day of the range, zeros for days without entries (days come from generate_series, entries are LEFT JOINed). */
    @Query(nativeQuery = true, value = """
            SELECT CAST(d.day AS text) AS "date", count(m.id) AS "entries", COALESCE(sum(m.kcal), 0) AS "kcal",
                   COALESCE(sum(m.protein), 0) AS "protein", COALESCE(sum(m.fat), 0) AS "fat",
                   COALESCE(sum(m.carbs), 0) AS "carbs"
            FROM (SELECT CAST(:from AS date) + g AS day
                  FROM generate_series(0, CAST(:to AS date) - CAST(:from AS date)) AS g) d
            LEFT JOIN meal_entries m ON m.user_id = :userId AND m.local_date = d.day AND m.deleted_at IS NULL
            GROUP BY d.day ORDER BY d.day""")
    List<RangeTotalsView> rangeTotals(@Param("userId") long userId, @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}
