package org.calcount.food.user;

import org.calcount.food.domain.UserIdentity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface UserIdentityRepository extends JpaRepository<UserIdentity, UserIdentity.Id> {

    /** Transaction-scoped advisory lock: serializes the first messages of one account. */
    @Query(value = "SELECT 1 FROM (SELECT pg_advisory_xact_lock(hashtextextended(:key, 0))) locked",
            nativeQuery = true)
    int lock(@Param("key") String key);
}
