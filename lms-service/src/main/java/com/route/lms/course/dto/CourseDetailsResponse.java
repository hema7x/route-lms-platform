package com.route.lms.course.dto;

import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseLevel;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.course.entity.Lesson;
import com.route.lms.course.entity.Tag;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

public record CourseDetailsResponse(
        Long id,
        String title,
        String description,
        CourseLevel level,
        CourseStatus status,
        Long instructorId,
        String instructorName,
        Long prerequisiteId,
        List<String> tags,
        List<LessonResponse> lessons,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<String> learn,
        String cover,
        BigDecimal price,
        String about,
        List<String> audience,
        List<String> requirements) {

    public CourseDetailsResponse withoutContent() {
        return new CourseDetailsResponse(id, title, description, level, status, instructorId, instructorName,
                prerequisiteId, tags, lessons.stream().map(LessonResponse::withoutContent).toList(), createdAt,
                updatedAt, learn, cover, price, about, audience, requirements);
    }

    public static CourseDetailsResponse from(Course course) {
        return new CourseDetailsResponse(
                course.getId(), course.getTitle(), course.getDescription(), course.getLevel(), course.getStatus(),
                course.getInstructor().getId(), course.getInstructor().getFullName(),
                course.getPrerequisite() == null ? null : course.getPrerequisite().getId(),
                course.getTags().stream().map(Tag::getName).sorted().toList(),
                course.getLessons().stream().sorted(Comparator.comparing(Lesson::getOrderIndex))
                        .map(LessonResponse::from).toList(),
                course.getCreatedAt(), course.getUpdatedAt(), course.getLearn(), course.getCover(),
                course.getPrice(), course.getAbout(), course.getAudience(), course.getRequirements());
    }
}
