package org.calcount.food.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;

/** A client account (Telegram today) linked to a user. Only the client gateways see external ids. */
@Entity
@Table(name = "user_identities")
public class UserIdentity {

    @Embeddable
    public record Id(String provider, String externalId) {}

    @EmbeddedId
    private Id id;

    @Column(nullable = false)
    private Long userId;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant lastSeenAt = Instant.now();

    protected UserIdentity() {}

    public UserIdentity(String provider, String externalId, Long userId) {
        this.id = new Id(provider, externalId);
        this.userId = userId;
    }

    public Id getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastSeenAt() {
        return lastSeenAt;
    }

    public void touch() {
        this.lastSeenAt = Instant.now();
    }
}
