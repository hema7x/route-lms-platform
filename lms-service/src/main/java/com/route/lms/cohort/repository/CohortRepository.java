package com.route.lms.cohort.repository;

import com.route.lms.cohort.entity.Cohort;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface CohortRepository extends JpaRepository<Cohort, Long> {

    @EntityGraph(attributePaths = "course")
    Optional<Cohort> findWithCourseById(Long id);

    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    Optional<Cohort> findForEnrollmentById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Cohort> findForUpdateById(Long id);
}
