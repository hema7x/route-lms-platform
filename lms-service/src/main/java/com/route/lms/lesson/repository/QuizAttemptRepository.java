package com.route.lms.lesson.repository;

import com.route.lms.lesson.entity.QuizAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, Long> {

    Optional<QuizAttempt> findByLessonIdAndStudentId(Long lessonId, Long studentId);

    @Modifying(flushAutomatically = true)
    @Query("delete from QuizAttempt a where a.lesson.id = :lessonId")
    void deleteAllOf(Long lessonId);
}
