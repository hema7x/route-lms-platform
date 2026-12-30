package com.route.lms.lesson.repository;

import com.route.lms.enrollment.repository.CountById;
import com.route.lms.lesson.entity.QuizQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface QuizQuestionRepository extends JpaRepository<QuizQuestion, Long> {

    List<QuizQuestion> findByLessonIdOrderByIdAsc(Long lessonId);

    @Query("""
            select new com.route.lms.enrollment.repository.CountById(q.lesson.id, count(q))
            from QuizQuestion q where q.lesson.course.id = :courseId group by q.lesson.id""")
    List<CountById> countByLesson(Long courseId);
}
