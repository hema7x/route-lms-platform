package com.route.lms.assignment.repository;

import com.route.lms.assignment.entity.Submission;
import com.route.lms.assignment.entity.SubmissionStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    boolean existsByAssignmentIdAndStudentId(Long assignmentId, Long studentId);

    List<Submission> findByAssignmentIdAndStatus(Long assignmentId, SubmissionStatus status);

    /** Writes only this column, so a grade given in the meantime is not overwritten. */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Submission s set s.aiFeedbackDraft = :draft where s.id = :id")
    void saveAiFeedbackDraft(Long id, String draft);

    List<Submission> findByAssignmentCohortId(Long cohortId);

    @EntityGraph(attributePaths = {"student", "assignment.cohort.course"})
    Optional<Submission> findWithCourseById(Long id);
}
