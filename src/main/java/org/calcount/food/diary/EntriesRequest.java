package org.calcount.food.diary;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** A batch of items from one message. requestId and the item index make the insert idempotent. */
public record EntriesRequest(
        @Schema(description = "request_id of the message (UUIDv5)") @NotNull UUID requestId,
        @Schema(description = "Internal user id") @NotNull Long userId,
        @Schema(description = "1 to 50 items") @NotEmpty @Size(max = 50) List<@Valid @NotNull EntryItem> items) {}
