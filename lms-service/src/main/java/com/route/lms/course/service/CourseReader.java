package com.route.lms.course.service;

import com.route.lms.common.config.CacheConfig;
import com.route.lms.common.error.ApiException;
import com.route.lms.course.dto.CourseDetailsResponse;
import com.route.lms.course.repository.CourseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CourseReader {

    private final CourseRepository courses;

    @Cacheable(CacheConfig.COURSES)
    @Transactional(readOnly = true)
    public CourseDetailsResponse load(Long id) {
        return courses.findWithDetailsById(id).map(CourseDetailsResponse::from).orElseThrow(CourseReader::notFound);
    }

    public static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "COURSE_NOT_FOUND", "Course not found");
    }
}
