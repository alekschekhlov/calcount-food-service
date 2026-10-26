package org.calcount.food.reply;

import java.util.UUID;
import org.calcount.food.domain.ReplySent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Marks of replies already sent to the client, keyed by request id. */
interface ReplyRepository extends JpaRepository<ReplySent, UUID> {

    /**
     * Inserts the mark; a repeat is a no-op. Native because the entity has no setter for
     * {@code sent_at}, which the database fills.
     */
    @Modifying
    @Query(nativeQuery = true, value = "INSERT INTO replies_sent (request_id) VALUES (:id) ON CONFLICT DO NOTHING")
    void mark(@Param("id") UUID requestId);
}
