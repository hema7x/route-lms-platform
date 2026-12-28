package com.route.lms.course.dto;

import com.route.lms.course.entity.CourseLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Body of both create and update. Tags are names; unknown ones are created. */
public record CourseRequest(
        @NotNull @Size(min = 3, max = 150) String title,
        @NotBlank String description,
        @NotNull CourseLevel level,
        Long prerequisiteId,
        @Size(max = 20) List<@NotBlank @Size(max = 50) String> tags) {

    public CourseRequest {
        title = title == null ? null : title.strip();
        tags = tags == null ? List.of() : tags;
    }
}
