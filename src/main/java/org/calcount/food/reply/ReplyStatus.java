package org.calcount.food.reply;

import java.time.Instant;
import java.util.UUID;

public record ReplyStatus(UUID requestId, boolean sent, Instant sentAt) {}
