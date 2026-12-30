package com.route.lms.chat.repository;

import com.route.lms.chat.entity.ChatMessage;
import com.route.lms.enrollment.repository.CountById;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    @EntityGraph(attributePaths = {"author", "file", "replyTo.author", "replyTo.file"})
    List<ChatMessage> findByCohortIdOrderByIdDesc(Long cohortId, Limit limit);

    @EntityGraph(attributePaths = {"author", "file"})
    List<ChatMessage> findByCohortIdAndFileIsNotNullOrderByIdDesc(Long cohortId);

    @EntityGraph(attributePaths = "cohort.course.instructor")
    Optional<ChatMessage> findWithCohortById(Long id);

    Optional<ChatMessage> findByIdAndCohortId(Long id, Long cohortId);

    @Query("""
            select m from ChatMessage m join fetch m.author left join fetch m.file
            where m.id in (select max(x.id) from ChatMessage x where x.cohort.id in :cohortIds group by x.cohort.id)""")
    List<ChatMessage> findLast(Collection<Long> cohortIds);

    @Query("""
            select new com.route.lms.enrollment.repository.CountById(m.cohort.id, count(m))
            from ChatMessage m left join ChatRead r on r.cohort.id = m.cohort.id and r.user.id = :userId
            where m.cohort.id in :cohortIds and m.author.id <> :userId and m.id > coalesce(r.lastMessageId, 0)
            group by m.cohort.id""")
    List<CountById> countUnread(Collection<Long> cohortIds, Long userId);

    @Query("select max(m.id) from ChatMessage m where m.cohort.id = :cohortId")
    Long findLastId(Long cohortId);
}
