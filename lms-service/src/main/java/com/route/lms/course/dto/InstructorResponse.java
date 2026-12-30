package com.route.lms.course.dto;

import java.util.List;

public record InstructorResponse(Long id, String name, String photoUrl, String bio, Double rating, long students,
                                 List<CourseSummaryResponse> courses) {
}
