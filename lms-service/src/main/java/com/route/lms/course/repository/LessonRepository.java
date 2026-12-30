package com.route.lms.course.repository;

import com.route.lms.course.entity.Lesson;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LessonRepository extends JpaRepository<Lesson, Long> {

    boolean existsByCourseIdAndOrderIndex(Long courseId, Integer orderIndex);

    Optional<Lesson> findByIdAndCourseId(Long id, Long courseId);

    long countByCourseId(Long courseId);

    boolean existsByCourseId(Long courseId);

    List<Lesson> findByCourseIdOrderByOrderIndexAsc(Long courseId);

    List<Lesson> findByCourseIdInOrderByOrderIndexAsc(Collection<Long> courseIds);

    @EntityGraph(attributePaths = "course.instructor")
    Optional<Lesson> findWithCourseById(Long id);

    @Query("""
            select new com.route.lms.course.repository.CourseNumbers(l.course.id, count(l), sum(l.durationMinutes))
            from Lesson l where l.course.id in :courseIds group by l.course.id""")
    List<CourseNumbers> count(Collection<Long> courseIds);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Lesson l set l.orderIndex = l.orderIndex + :by where l.course.id = :courseId")
    void shiftOrder(Long courseId, int by);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Lesson l set l.orderIndex = :order where l.id = :id")
    void setOrder(Long id, int order);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Lesson l where l.id = :id")
    void deleteLesson(Long id);
}
