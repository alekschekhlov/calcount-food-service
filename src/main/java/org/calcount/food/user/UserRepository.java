package org.calcount.food.user;

import org.calcount.food.domain.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

/** Plain CRUD of {@link AppUser}; nothing custom. */
interface UserRepository extends JpaRepository<AppUser, Long> {}
