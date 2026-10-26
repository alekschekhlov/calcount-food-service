package org.calcount.food.idempotency;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code lockTimeout}: how long a duplicate waits for the first request with the same key before it gets 409.
 * {@code retention}: keys and sent-reply marks older than this are deleted; equals the retention of
 * meals.requests.v1, so a redelivered message never outlives its key.
 */
@ConfigurationProperties("food.idempotency")
public record IdempotencyProperties(
        @DefaultValue("2s") Duration lockTimeout,
        @DefaultValue("7d") Duration retention) {}
