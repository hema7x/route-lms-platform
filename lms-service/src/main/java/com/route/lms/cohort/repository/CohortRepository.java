package com.route.lms.cohort.repository;

import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface CohortRepository extends JpaRepository<Cohort, Long> {

    @EntityGraph(attributePaths = "course")
    Optional<Cohort> findWithCourseById(Long id);

    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    Optional<Cohort> findForEnrollmentById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Cohort> findForUpdateById(Long id);

    List<Cohort> findByCourseIdAndStatusInOrderByStartDateAsc(Long courseId, Collection<CohortStatus> statuses);

    @Query("""
            select c from Cohort c join fetch c.course k join fetch k.instructor
            where k.instructor.id = :instructorId order by c.id desc""")
    List<Cohort> findTaughtBy(Long instructorId);

    @Query("select c from Cohort c join fetch c.course k join fetch k.instructor order by c.id desc")
    List<Cohort> findAllWithCourse();

    @Query("""
            select distinct c.course.id from Cohort c
            where c.course.id in :courseIds and c.status = CohortStatus.OPEN
              and c.capacity > (select count(e) from Enrollment e
                                where e.cohort = c and e.status <> EnrollmentStatus.WITHDRAWN)""")
    Set<Long> findCoursesWithPlaces(Collection<Long> courseIds);

    @EntityGraph(attributePaths = "course")
    List<Cohort> findWithCourseByIdIn(Collection<Long> ids);
}
