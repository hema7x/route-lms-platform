package com.route.lms.chat.repository;

import com.route.lms.chat.entity.ChatReaction;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ChatReactionRepository extends JpaRepository<ChatReaction, Long> {

    @EntityGraph(attributePaths = "user")
    List<ChatReaction> findByMessageIdInOrderByIdAsc(Collection<Long> messageIds);

    Optional<ChatReaction> findByMessageIdAndUserIdAndEmoji(Long messageId, Long userId, Integer emoji);
}
