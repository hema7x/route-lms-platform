package com.route.lms.enrollment.repository;

import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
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

    Optional<Enrollment> findByStudentIdAndCohortId(Long studentId, Long cohortId);

    @EntityGraph(attributePaths = "cohort")
    List<Enrollment> findByStudentIdAndCohortCourseId(Long studentId, Long courseId);

    @Query("""
            select count(e) > 0 from Enrollment e
            where e.student.id = :studentId and e.cohort.course.id = :courseId
              and (e.status = EnrollmentStatus.ACTIVE and e.accessActive = true
                   or e.status in (EnrollmentStatus.PASSED, EnrollmentStatus.FAILED))""")
    boolean canStudy(Long studentId, Long courseId);

    @Query("""
            select e from Enrollment e join fetch e.student
            where e.cohort.id = :cohortId and e.status = EnrollmentStatus.ACTIVE and e.accessActive = true""")
    List<Enrollment> findMembers(Long cohortId);

    @Query("""
            select e from Enrollment e join fetch e.student
            where e.cohort.id = :cohortId and e.status = EnrollmentStatus.ACTIVE and e.accessActive = true
              and not exists (select 1 from Submission s
                              where s.assignment.id = :assignmentId and s.student = e.student)""")
    List<Enrollment> findMembersWithoutSubmission(Long cohortId, Long assignmentId);

    @Query("""
            select e from Enrollment e join fetch e.student join fetch e.cohort c join fetch c.course k
            join fetch k.instructor where c.id = :cohortId order by e.student.fullName, e.id""")
    List<Enrollment> findRoster(Long cohortId);

    @Query("""
            select e from Enrollment e join fetch e.student join fetch e.cohort c join fetch c.course k
            join fetch k.instructor
            where k.instructor.id = :instructorId and e.status <> EnrollmentStatus.WITHDRAWN
            order by e.student.fullName, c.id desc""")
    List<Enrollment> findTaughtBy(Long instructorId);

    @Query("""
            select e from Enrollment e join fetch e.cohort c join fetch c.course k join fetch k.instructor
            where e.student.id = :studentId order by e.id desc""")
    List<Enrollment> findLearning(Long studentId);

    @Query("""
            select new com.route.lms.enrollment.repository.CountById(e.cohort.id, count(e))
            from Enrollment e where e.cohort.id in :cohortIds and e.status in :statuses group by e.cohort.id""")
    List<CountById> countByCohort(Collection<Long> cohortIds, Collection<EnrollmentStatus> statuses);

    @Query("""
            select new com.route.lms.enrollment.repository.CountById(e.cohort.course.id, count(distinct e.student.id))
            from Enrollment e
            where e.cohort.course.id in :courseIds and e.status <> EnrollmentStatus.WITHDRAWN
            group by e.cohort.course.id""")
    List<CountById> countStudentsByCourse(Collection<Long> courseIds);

    @Query("""
            select count(distinct e.student.id) from Enrollment e
            where e.cohort.course.instructor.id = :instructorId and e.status <> EnrollmentStatus.WITHDRAWN""")
    long countStudentsOf(Long instructorId);

    @Query("""
            select e.cohort.id from Enrollment e
            where e.student.id = :studentId and e.status = EnrollmentStatus.ACTIVE and e.accessActive = true""")
    List<Long> findActiveCohortIds(Long studentId);

    @Query("""
            select e.cohort.id from Enrollment e
            where e.student.id = :studentId and e.status <> EnrollmentStatus.WITHDRAWN
              and (e.status <> EnrollmentStatus.ACTIVE or e.accessActive = true)""")
    List<Long> findOpenCohortIds(Long studentId);

    @Query("""
            select count(a) from Assignment a, Enrollment e
            where e.cohort = a.cohort and e.student.id = :studentId and e.status = EnrollmentStatus.ACTIVE
              and e.accessActive = true
              and not exists (select 1 from Submission s where s.assignment = a and s.student.id = :studentId)""")
    long countAssignmentsToSubmit(Long studentId);
}
