package org.calcount.food.usage;

import java.time.LocalDate;
import java.util.List;
import org.calcount.food.domain.LlmUsageDaily;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Token counters ({@code llm_usage_daily}); written only by the native upsert, read through the derived query. */
interface LlmUsageRepository extends JpaRepository<LlmUsageDaily, LlmUsageDaily.Id> {

    /**
     * Atomic upsert: the first call of a (user, date, model) inserts requests = 1, later calls add
     * to the counters in SQL, so concurrent requests do not lose updates (a read-modify-write
     * through the entity would).
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO llm_usage_daily AS d (user_id, usage_date, model, requests, input_tokens,
                                              output_tokens, cache_read_tokens, cache_write_tokens)
            VALUES (:userId, :date, :model, 1, :input, :output, :cacheRead, :cacheWrite)
            ON CONFLICT (user_id, usage_date, model) DO UPDATE SET
                requests           = d.requests + 1,
                input_tokens       = d.input_tokens + EXCLUDED.input_tokens,
                output_tokens      = d.output_tokens + EXCLUDED.output_tokens,
                cache_read_tokens  = d.cache_read_tokens + EXCLUDED.cache_read_tokens,
                cache_write_tokens = d.cache_write_tokens + EXCLUDED.cache_write_tokens""")
    void add(@Param("userId") long userId, @Param("date") LocalDate date, @Param("model") String model,
            @Param("input") long input, @Param("output") long output, @Param("cacheRead") long cacheRead,
            @Param("cacheWrite") long cacheWrite);

    /** Counters of a user for dates from..to inclusive, by date then model. */
    List<LlmUsageDaily> findByIdUserIdAndIdUsageDateBetweenOrderByIdUsageDateAscIdModelAsc(
            long userId, LocalDate from, LocalDate to);
}
