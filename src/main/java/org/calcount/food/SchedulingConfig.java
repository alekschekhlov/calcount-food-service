package org.calcount.food;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Scheduled jobs are off for the one-shot migrate run: a scheduler thread would keep the JVM alive. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "food.jobs.enabled", matchIfMissing = true)
class SchedulingConfig {}
