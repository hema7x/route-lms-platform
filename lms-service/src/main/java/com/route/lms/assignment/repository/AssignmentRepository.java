package com.route.lms.assignment.repository;

import com.route.lms.assignment.entity.Assignment;
import com.route.lms.enrollment.repository.CountById;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    @EntityGraph(attributePaths = "cohort.course")
    Optional<Assignment> findWithCourseById(Long id);

    List<Assignment> findByCohortId(Long cohortId);

    @EntityGraph(attributePaths = "cohort")
    Optional<Assignment> findWithCohortById(Long id);

    List<Assignment> findByCohortIdInOrderByDueAtAsc(Collection<Long> cohortIds);

    @Query("""
            select a from Assignment a join fetch a.cohort c join fetch c.course k
            where k.instructor.id = :instructorId order by a.dueAt desc""")
    List<Assignment> findTaughtBy(Long instructorId);

    @Query("""
            select a from Assignment a join fetch a.cohort c
            where a.dueAt >= :from and a.dueAt < :until and c.status in (CohortStatus.OPEN, CohortStatus.IN_PROGRESS)""")
    List<Assignment> findDueBetween(LocalDateTime from, LocalDateTime until);

    @Query("""
            select new com.route.lms.enrollment.repository.CountById(a.cohort.id, count(a))
            from Assignment a where a.cohort.id in :cohortIds group by a.cohort.id""")
    List<CountById> countByCohorts(Collection<Long> cohortIds);
}
