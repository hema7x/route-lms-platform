package com.route.lms.assignment.repository;

import com.route.lms.assignment.entity.Submission;
import com.route.lms.assignment.entity.SubmissionStatus;
import com.route.lms.enrollment.repository.CountById;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    boolean existsByAssignmentIdAndStudentId(Long assignmentId, Long studentId);

    List<Submission> findByAssignmentIdAndStatus(Long assignmentId, SubmissionStatus status);

    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Submission s set s.aiFeedbackDraft = :draft where s.id = :id")
    void saveAiFeedbackDraft(Long id, String draft);

    List<Submission> findByAssignmentCohortId(Long cohortId);

    @EntityGraph(attributePaths = {"student", "assignment.cohort.course"})
    Optional<Submission> findWithCourseById(Long id);

    Optional<Submission> findByAssignmentIdAndStudentId(Long assignmentId, Long studentId);

    List<Submission> findByStudentId(Long studentId);

    @EntityGraph(attributePaths = "student")
    List<Submission> findByAssignmentIdIn(Collection<Long> assignmentIds);

    @Query("""
            select s from Submission s join fetch s.assignment a
            where s.student.id = :studentId and a.cohort.course.instructor.id = :instructorId
            order by s.id desc""")
    List<Submission> findWorkFor(Long studentId, Long instructorId);

    @Query("""
            select s from Submission s join fetch s.student join fetch s.assignment a
            where a.cohort.course.instructor.id = :instructorId and s.finalScore is null
              and a.cohort.status in (CohortStatus.OPEN, CohortStatus.IN_PROGRESS)
            order by s.id""")
    List<Submission> findToGrade(Long instructorId);

    @Query("""
            select count(s) from Submission s
            where s.assignment.cohort.course.instructor.id = :instructorId and s.finalScore is null
              and s.assignment.cohort.status in (CohortStatus.OPEN, CohortStatus.IN_PROGRESS)""")
    long countToGrade(Long instructorId);

    @Query("""
            select new com.route.lms.enrollment.repository.CountById(e.id, count(s))
            from Enrollment e join Submission s on s.student = e.student and s.assignment.cohort = e.cohort
            where e.id in :enrollmentIds group by e.id""")
    List<CountById> countByEnrollments(Collection<Long> enrollmentIds);
}
