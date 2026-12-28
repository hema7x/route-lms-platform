package com.route.lms.course.service;

import com.route.lms.common.error.ApiException;
import com.route.lms.course.dto.CourseDetailsResponse;
import com.route.lms.course.repository.CourseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Loads course details without checking who asks; CourseService does that. */
@Service
@RequiredArgsConstructor
public class CourseReader {

    private final CourseRepository courses;

    @Transactional(readOnly = true)
    public CourseDetailsResponse load(Long id) {
        return courses.findWithDetailsById(id).map(CourseDetailsResponse::from).orElseThrow(CourseReader::notFound);
    }

    static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "COURSE_NOT_FOUND", "Course not found");
    }
}
