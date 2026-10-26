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

    /** Primary key (provider, external_id); one user has at most one identity per provider. */
    @Embeddable
    public record Id(String provider, String externalId) {}

    @EmbeddedId
    private Id id;

    /** The user behind the account; deleting the user deletes the identity. */
    @Column(nullable = false)
    private Long userId;

    /** Set by Hibernate on insert. */
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    /** Time of the latest message from this account, refreshed by {@link #touch()}. */
    @Column(nullable = false)
    private Instant lastSeenAt = Instant.now();

    protected UserIdentity() {}

    /** @param provider client type, currently {@code telegram}
     * @param externalId the client's own id for the account, as text */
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

    /** Records that the account was just seen. */
    public void touch() {
        this.lastSeenAt = Instant.now();
    }
}
