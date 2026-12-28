package com.route.lms.assignment.repository;

import com.route.lms.assignment.entity.Submission;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    boolean existsByAssignmentIdAndStudentId(Long assignmentId, Long studentId);

    List<Submission> findByAssignmentCohortId(Long cohortId);

    @EntityGraph(attributePaths = {"student", "assignment.cohort.course"})
    Optional<Submission> findWithCourseById(Long id);
}
