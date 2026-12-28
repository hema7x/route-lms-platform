package com.route.lms.course.repository;

import com.route.lms.course.entity.Lesson;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LessonRepository extends JpaRepository<Lesson, Long> {

    boolean existsByCourseIdAndOrderIndex(Long courseId, Integer orderIndex);

    Optional<Lesson> findByIdAndCourseId(Long id, Long courseId);

    long countByCourseId(Long courseId);

    boolean existsByCourseId(Long courseId);
}
