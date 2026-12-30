package com.route.lms.course.service;

import com.route.lms.cohort.repository.CohortRepository;
import com.route.lms.course.dto.CourseSummaryResponse;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseArt;
import com.route.lms.course.entity.Tag;
import com.route.lms.course.repository.CourseNumbers;
import com.route.lms.course.repository.CourseRating;
import com.route.lms.course.repository.CourseReviewRepository;
import com.route.lms.course.repository.LessonRepository;
import com.route.lms.course.repository.SavedCourseRepository;
import com.route.lms.enrollment.repository.CountById;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CourseCards {

    private final LessonRepository lessons;
    private final CourseReviewRepository reviews;
    private final SavedCourseRepository saved;
    private final EnrollmentRepository enrollments;
    private final CohortRepository cohorts;

    @Transactional(readOnly = true)
    public List<CourseSummaryResponse> describe(List<Course> courses, Long userId) {
        if (courses.isEmpty()) {
            return List.of();
        }
        List<Long> ids = courses.stream().map(Course::getId).toList();
        Map<Long, CourseNumbers> numbers = lessons.count(ids).stream()
                .collect(Collectors.toMap(CourseNumbers::id, Function.identity()));
        Map<Long, CourseRating> ratings = reviews.rate(ids).stream()
                .collect(Collectors.toMap(CourseRating::id, Function.identity()));
        Map<Long, Long> students = CountById.toMap(enrollments.countStudentsByCourse(ids));
        Set<Long> open = cohorts.findCoursesWithPlaces(ids);
        Set<Long> kept = saved.findSaved(userId, ids);
        return courses.stream().map(course -> {
            CourseNumbers number = numbers.get(course.getId());
            CourseRating rating = ratings.get(course.getId());
            return new CourseSummaryResponse(course.getId(), course.getTitle(), course.getLevel(),
                    course.getInstructor().getFullName(), course.getCreatedAt(), course.getInstructor().getId(),
                    course.getDescription(), course.getStatus(), CourseArt.of(course),
                    course.getTags().stream().map(Tag::getName).sorted().toList(),
                    number == null ? 0 : number.lessons(), number == null ? 0 : number.minutes(),
                    rating == null ? null : rating.average(), rating == null ? 0 : rating.count(),
                    students.getOrDefault(course.getId(), 0L), kept.contains(course.getId()),
                    course.getPrerequisite() == null ? null : course.getPrerequisite().getId(),
                    open.contains(course.getId()), course.getPrice());
        }).toList();
    }
}
