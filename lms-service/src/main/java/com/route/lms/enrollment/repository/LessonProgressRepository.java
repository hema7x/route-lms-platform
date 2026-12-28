package com.route.lms.enrollment.repository;

import com.route.lms.enrollment.entity.LessonProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface LessonProgressRepository extends JpaRepository<LessonProgress, Long> {

    Optional<LessonProgress> findByEnrollmentIdAndLessonId(Long enrollmentId, Long lessonId);

    long countByEnrollmentId(Long enrollmentId);

    @Query("""
            select new com.route.lms.enrollment.repository.CountById(p.enrollment.id, count(p))
            from LessonProgress p
            where p.enrollment.student.id = :studentId
            group by p.enrollment.id""")
    List<CountById> countCompletedByEnrollment(Long studentId);

    @Query("""
            select new com.route.lms.enrollment.repository.CountById(l.course.id, count(l))
            from Lesson l
            where l.course.id in (select e.cohort.course.id from Enrollment e where e.student.id = :studentId)
            group by l.course.id""")
    List<CountById> countLessonsByCourse(Long studentId);
}
