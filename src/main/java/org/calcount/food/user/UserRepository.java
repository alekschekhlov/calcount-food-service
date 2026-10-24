package org.calcount.food.user;

import org.calcount.food.domain.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

interface UserRepository extends JpaRepository<AppUser, Long> {}
