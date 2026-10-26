package org.calcount.food.domain;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;

/** Claude tokens per user, day (user's time zone) and model. Written only by a native upsert. */
@Entity
@Table(name = "llm_usage_daily")
public class LlmUsageDaily {

    /** Primary key (user_id, usage_date, model). */
    @Embeddable
    public record Id(Long userId, LocalDate usageDate, String model) {}

    @EmbeddedId
    private Id id;

    /** Number of Claude requests counted in this row. */
    private int requests;

    /** Uncached input tokens, summed over the requests. */
    private long inputTokens;

    /** Output tokens, summed over the requests. */
    private long outputTokens;

    /** Input tokens served from the prompt cache. */
    private long cacheReadTokens;

    /** Input tokens written to the prompt cache. */
    private long cacheWriteTokens;

    protected LlmUsageDaily() {}

    public Id getId() {
        return id;
    }

    public int getRequests() {
        return requests;
    }

    public long getInputTokens() {
        return inputTokens;
    }

    public long getOutputTokens() {
        return outputTokens;
    }

    public long getCacheReadTokens() {
        return cacheReadTokens;
    }

    public long getCacheWriteTokens() {
        return cacheWriteTokens;
    }
}
