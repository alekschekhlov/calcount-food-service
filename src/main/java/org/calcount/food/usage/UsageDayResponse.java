package org.calcount.food.usage;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import org.calcount.food.domain.LlmUsageDaily;

public record UsageDayResponse(
        @Schema(description = "Local day of the user") LocalDate date,
        @Schema(description = "Claude model id", example = "claude-sonnet-5-5") String model,
        @Schema(description = "Number of Claude calls that day") int requests,
        @Schema(description = "Input tokens") long inputTokens,
        @Schema(description = "Output tokens") long outputTokens,
        @Schema(description = "Input tokens read from the prompt cache") long cacheReadTokens,
        @Schema(description = "Input tokens written to the prompt cache") long cacheWriteTokens) {

    static UsageDayResponse of(LlmUsageDaily row) {
        return new UsageDayResponse(row.getId().usageDate(), row.getId().model(), row.getRequests(),
                row.getInputTokens(), row.getOutputTokens(), row.getCacheReadTokens(), row.getCacheWriteTokens());
    }
}
