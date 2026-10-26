package org.calcount.food.idempotency;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Deletes idempotency keys and sent-reply marks older than the retention (7 days by default). */
@Component
public class IdempotencyCleanup {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyCleanup.class);

    private final JdbcClient jdbc;
    private final IdempotencyProperties properties;

    public IdempotencyCleanup(JdbcClient jdbc, IdempotencyProperties properties) {
        this.jdbc = jdbc;
        this.properties = properties;
    }

    /**
     * Runs daily (cron {@code food.idempotency.cleanup-cron}, default 03:17) in one transaction.
     * Both retentions equal the retention of the Kafka topic, so a redelivered message never
     * outlives its key.
     */
    @Scheduled(cron = "${food.idempotency.cleanup-cron:0 17 3 * * *}")
    @Transactional
    public void deleteExpired() {
        long seconds = properties.retention().toSeconds();
        int keys = jdbc.sql("DELETE FROM idempotency_keys WHERE created_at < now() - interval '1 second' * :s")
                .param("s", seconds).update();
        int replies = jdbc.sql("DELETE FROM replies_sent WHERE sent_at < now() - interval '1 second' * :s")
                .param("s", seconds).update();
        log.info("Deleted {} idempotency keys and {} reply marks older than {} s", keys, replies, seconds);
    }
}
