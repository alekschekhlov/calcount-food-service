package org.calcount.food.reply;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record ReplyStatus(
        @Schema(description = "request_id of the meal request") UUID requestId,
        @Schema(description = "Whether the reply was marked as sent") boolean sent,
        @Schema(description = "When it was marked, null if not sent", nullable = true) Instant sentAt) {}
