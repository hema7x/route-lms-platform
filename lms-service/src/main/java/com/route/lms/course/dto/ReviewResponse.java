package com.route.lms.course.dto;

import com.route.lms.course.entity.CourseReview;
import com.route.lms.user.dto.PersonResponse;

import java.time.LocalDateTime;

public record ReviewResponse(Long id, PersonResponse student, int rating, String content, LocalDateTime createdAt) {

    public static ReviewResponse from(CourseReview review) {
        return new ReviewResponse(review.getId(), PersonResponse.from(review.getStudent()), review.getRating(),
                review.getContent(), review.getCreatedAt());
    }
}
