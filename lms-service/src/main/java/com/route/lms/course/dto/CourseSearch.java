package com.route.lms.course.dto;

import com.route.lms.course.entity.CourseLevel;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

public record CourseSearch(
        String q,
        CourseLevel level,
        String tag,
        @Min(0) Integer page,
        @Min(1) @Max(50) Integer size,
        @Pattern(regexp = "title|newest|rating", message = "must be title, newest or rating") String sort,
        Boolean saved) {

    public CourseSearch {
        page = page == null ? 0 : page;
        size = size == null ? 10 : size;
        sort = sort == null ? "newest" : sort;
    }
}
