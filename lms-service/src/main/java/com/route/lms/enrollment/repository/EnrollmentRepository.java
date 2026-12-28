package com.route.lms.enrollment.repository;

import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    boolean existsByStudentIdAndCohortId(Long studentId, Long cohortId);

    boolean existsByStudentIdAndCohortIdAndStatus(Long studentId, Long cohortId, EnrollmentStatus status);

    boolean existsByStudentIdAndCohortCourseIdAndStatusNot(Long studentId, Long courseId, EnrollmentStatus status);

    boolean existsByStudentIdAndCohortCourseIdAndStatus(Long studentId, Long courseId, EnrollmentStatus status);

    boolean existsByStudentIdAndCohortIdAndStatusNot(Long studentId, Long cohortId, EnrollmentStatus status);

    @EntityGraph(attributePaths = "student")
    List<Enrollment> findByCohortIdAndStatus(Long cohortId, EnrollmentStatus status);

    @EntityGraph(attributePaths = "student")
    List<Enrollment> findByCohortIdAndFinalGradeIsNotNull(Long cohortId);

    long countByCohortIdAndStatus(Long cohortId, EnrollmentStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Enrollment> findForUpdateById(Long id);

    @EntityGraph(attributePaths = "cohort")
    Optional<Enrollment> findWithCohortById(Long id);

    @EntityGraph(attributePaths = "cohort.course")
    List<Enrollment> findByStudentIdOrderByEnrolledAtDescIdDesc(Long studentId);

    @EntityGraph(attributePaths = "student")
    Page<Enrollment> findByCohortIdAndStatusNot(Long cohortId, EnrollmentStatus status, Pageable pageable);
}
