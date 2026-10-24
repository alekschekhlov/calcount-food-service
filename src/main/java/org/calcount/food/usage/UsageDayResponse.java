package org.calcount.food.usage;

import java.time.LocalDate;
import org.calcount.food.domain.LlmUsageDaily;

public record UsageDayResponse(
        LocalDate date, String model, int requests, long inputTokens, long outputTokens,
        long cacheReadTokens, long cacheWriteTokens) {

    static UsageDayResponse of(LlmUsageDaily row) {
        return new UsageDayResponse(row.getId().usageDate(), row.getId().model(), row.getRequests(),
                row.getInputTokens(), row.getOutputTokens(), row.getCacheReadTokens(), row.getCacheWriteTokens());
    }
}
