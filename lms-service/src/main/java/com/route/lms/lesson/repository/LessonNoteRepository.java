package com.route.lms.lesson.repository;

import com.route.lms.lesson.entity.LessonNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LessonNoteRepository extends JpaRepository<LessonNote, Long> {

    Optional<LessonNote> findByLessonIdAndUserId(Long lessonId, Long userId);
}
