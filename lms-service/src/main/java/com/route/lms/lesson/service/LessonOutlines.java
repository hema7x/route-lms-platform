package com.route.lms.lesson.service;

import com.route.lms.course.repository.LessonRepository;
import com.route.lms.enrollment.repository.CountById;
import com.route.lms.enrollment.repository.LessonProgressRepository;
import com.route.lms.lesson.dto.LessonOutline;
import com.route.lms.lesson.repository.QuizQuestionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class LessonOutlines {

    private final LessonRepository lessons;
    private final QuizQuestionRepository questions;
    private final LessonProgressRepository progress;

    @Transactional(readOnly = true)
    public List<LessonOutline> of(Long courseId, Long enrollmentId) {
        Map<Long, Long> quiz = CountById.toMap(questions.countByLesson(courseId));
        Set<Long> done = enrollmentId == null ? Set.of() : progress.findCompleted(enrollmentId);
        return lessons.findByCourseIdOrderByOrderIndexAsc(courseId).stream()
                .map(lesson -> new LessonOutline(lesson.getId(), lesson.getTitle(), lesson.getDurationMinutes(),
                        lesson.hasVideo(), lesson.getFiles().size(),
                        quiz.getOrDefault(lesson.getId(), 0L).intValue(), done.contains(lesson.getId())))
                .toList();
    }
}
