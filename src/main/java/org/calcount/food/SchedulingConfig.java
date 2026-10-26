package org.calcount.food;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables {@code @Scheduled} jobs (idempotency cleanup). Off when {@code food.jobs.enabled=false},
 * which the one-shot migrate profile sets: a scheduler thread would keep the JVM alive.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "food.jobs.enabled", matchIfMissing = true)
class SchedulingConfig {}
