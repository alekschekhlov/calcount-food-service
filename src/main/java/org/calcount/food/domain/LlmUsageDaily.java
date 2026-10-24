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

    @Embeddable
    public record Id(Long userId, LocalDate usageDate, String model) {}

    @EmbeddedId
    private Id id;

    private int requests;

    private long inputTokens;

    private long outputTokens;

    private long cacheReadTokens;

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
