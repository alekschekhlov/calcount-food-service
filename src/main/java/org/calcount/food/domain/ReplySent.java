package org.calcount.food.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Marks that the reply to a request was sent ({@code replies_sent}), so a redelivered Kafka message
 * does not send it twice. Written only by a native insert; old marks are removed by
 * {@code IdempotencyCleanup}.
 */
@Entity
@Table(name = "replies_sent")
public class ReplySent {

    /** The request id of the user message the reply answers. */
    @Id
    private UUID requestId;

    /** Filled by the database ({@code DEFAULT now()}); never written by JPA. */
    @Column(nullable = false, insertable = false, updatable = false)
    private Instant sentAt;

    protected ReplySent() {}

    public UUID getRequestId() {
        return requestId;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}
