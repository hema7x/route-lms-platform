package com.route.lms.chat.repository;

import com.route.lms.chat.entity.ChatRead;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ChatReadRepository extends JpaRepository<ChatRead, Long> {

    Optional<ChatRead> findByCohortIdAndUserId(Long cohortId, Long userId);
}
