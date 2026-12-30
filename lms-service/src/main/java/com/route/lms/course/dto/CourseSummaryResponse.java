package com.route.lms.course.dto;

import com.route.lms.course.entity.CourseLevel;
import com.route.lms.course.entity.CourseStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record CourseSummaryResponse(Long id, String title, CourseLevel level, String instructorName,
                                    LocalDateTime createdAt, Long instructorId, String description, CourseStatus status,
                                    String art, List<String> tags, long lessons, long minutes, Double rating,
                                    long reviews, long students, boolean saved, Long prerequisiteId,
                                    boolean open, BigDecimal price) {
}
