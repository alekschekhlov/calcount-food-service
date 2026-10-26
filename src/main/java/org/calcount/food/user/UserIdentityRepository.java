package org.calcount.food.user;

import org.calcount.food.domain.UserIdentity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Client accounts by (provider, external id). */
interface UserIdentityRepository extends JpaRepository<UserIdentity, UserIdentity.Id> {

    /**
     * Transaction-scoped advisory lock: serializes the first messages of one account. The lock
     * covers a row that does not exist yet, which {@code SELECT ... FOR UPDATE} cannot, and is
     * released at commit. It is a native query because it calls a function; the wrapping SELECT
     * gives Spring Data a result to read.
     *
     * @param key provider and external id joined by a colon; hashed to the 64-bit lock id
     * @return always 1
     */
    @Query(value = "SELECT 1 FROM (SELECT pg_advisory_xact_lock(hashtextextended(:key, 0))) locked",
            nativeQuery = true)
    int lock(@Param("key") String key);
}
