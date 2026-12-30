package com.route.lms.enrollment.repository;

import com.route.lms.enrollment.entity.LessonProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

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

    @Query("select p.lesson.id from LessonProgress p where p.enrollment.id = :enrollmentId")
    Set<Long> findCompleted(Long enrollmentId);

    @Query("""
            select new com.route.lms.enrollment.repository.CompletedLesson(p.enrollment.id, p.lesson.id)
            from LessonProgress p where p.enrollment.student.id = :studentId""")
    List<CompletedLesson> findCompletedOf(Long studentId);

    @Query("""
            select new com.route.lms.enrollment.repository.CountById(p.enrollment.id, count(p))
            from LessonProgress p where p.enrollment.id in :enrollmentIds group by p.enrollment.id""")
    List<CountById> countByEnrollments(Collection<Long> enrollmentIds);

    @Modifying(flushAutomatically = true)
    @Query("delete from LessonProgress p where p.lesson.id = :lessonId")
    void deleteAllOf(Long lessonId);
}
