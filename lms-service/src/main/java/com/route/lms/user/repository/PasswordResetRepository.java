package com.route.lms.user.repository;

import com.route.lms.user.entity.PasswordReset;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface PasswordResetRepository extends JpaRepository<PasswordReset, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<PasswordReset> findByToken(String token);

    @Modifying(flushAutomatically = true)
    @Query("delete from PasswordReset r where r.user.id = :userId")
    void deleteAllOf(Long userId);
}
