package org.calcount.food.diary;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** A batch of items from one message. requestId and the item index make the insert idempotent. */
public record EntriesRequest(
        @NotNull UUID requestId,
        @NotNull Long userId,
        @NotEmpty @Size(max = 50) List<@Valid @NotNull EntryItem> items) {}
