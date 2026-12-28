package com.route.lms.assignment.repository;

import com.route.lms.assignment.entity.Assignment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    @EntityGraph(attributePaths = "cohort.course")
    Optional<Assignment> findWithCourseById(Long id);

    List<Assignment> findByCohortId(Long cohortId);

    @EntityGraph(attributePaths = "cohort")
    Optional<Assignment> findWithCohortById(Long id);
}
