package org.calcount.food.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Marks that the reply to a request was sent. Written only by a native insert. */
@Entity
@Table(name = "replies_sent")
public class ReplySent {

    @Id
    private UUID requestId;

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
