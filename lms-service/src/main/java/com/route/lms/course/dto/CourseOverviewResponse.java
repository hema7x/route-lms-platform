package com.route.lms.course.dto;

import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.lesson.dto.LessonOutline;
import com.route.lms.user.dto.PersonResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CourseOverviewResponse(Long id, String art, Double rating, long students, boolean saved,
                                     PersonResponse instructor, String instructorBio, CourseLink prerequisite,
                                     BigDecimal prerequisiteGrade, List<CourseLink> next, List<LessonOutline> lessons,
                                     List<GroupOffer> groups, List<ReviewResponse> reviews, boolean enrolled,
                                     boolean canReview) {

    public record CourseLink(Long id, String title) {
    }

    public record GroupOffer(Long id, String name, String meets, LocalDate startDate, LocalDate endDate,
                             CohortStatus status, long taken, int capacity, EnrollmentStatus myStatus) {
    }
}
