package com.route.lms.course.service;

import com.route.lms.assignment.repository.SubmissionRepository;
import com.route.lms.course.dto.TeachingHomeResponse;
import com.route.lms.course.repository.CourseReviewRepository;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.lesson.repository.LessonPostRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TeachingHomeService {

    private final EnrollmentRepository enrollments;
    private final CourseReviewRepository reviews;
    private final SubmissionRepository submissions;
    private final LessonPostRepository posts;

    @Transactional(readOnly = true)
    public TeachingHomeResponse of(Long instructorId) {
        return new TeachingHomeResponse(enrollments.countStudentsOf(instructorId), reviews.averageOf(instructorId),
                submissions.findToGrade(instructorId).stream()
                        .map(s -> new TeachingHomeResponse.ToGrade(s.getId(), s.getAssignment().getId(),
                                s.getStudent().getFullName(), s.getAssignment().getTitle(), s.isLate())).toList(),
                posts.findUnanswered(instructorId, Limit.of(20)).stream()
                        .map(p -> new TeachingHomeResponse.ToAnswer(p.getLesson().getId(), p.getContent(),
                                p.getAuthor().getFullName(), p.getCreatedAt())).toList());
    }
}
