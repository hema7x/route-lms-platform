package com.route.lms.course.controller;

import com.route.lms.common.dto.PageResponse;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.course.dto.CourseDetailsResponse;
import com.route.lms.course.dto.CourseRequest;
import com.route.lms.course.dto.CourseSearch;
import com.route.lms.course.dto.CourseSummaryResponse;
import com.route.lms.course.dto.LessonRequest;
import com.route.lms.course.dto.LessonResponse;
import com.route.lms.course.service.CourseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/courses")
@RequiredArgsConstructor
public class CourseController {

    private static final String INSTRUCTOR_OR_ADMIN = "hasAnyRole('INSTRUCTOR', 'ADMIN')";

    private final CourseService courseService;

    @GetMapping
    public PageResponse<CourseSummaryResponse> search(@Valid @ParameterObject CourseSearch search,
                                                      @AuthenticationPrincipal AuthenticatedUser user) {
        return courseService.search(search, user.id());
    }

    @GetMapping("/{id}")
    public CourseDetailsResponse details(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return courseService.details(id, user);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public CourseDetailsResponse create(@Valid @RequestBody CourseRequest request,
                                        @AuthenticationPrincipal AuthenticatedUser user) {
        return courseService.create(request, user);
    }

    @PutMapping("/{id}")
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public CourseDetailsResponse update(@PathVariable Long id, @Valid @RequestBody CourseRequest request,
                                        @AuthenticationPrincipal AuthenticatedUser user) {
        return courseService.update(id, request, user);
    }

    @PostMapping("/{id}/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public LessonResponse addLesson(@PathVariable Long id, @Valid @RequestBody LessonRequest request,
                                    @AuthenticationPrincipal AuthenticatedUser user) {
        return courseService.addLesson(id, request, user);
    }

    @PatchMapping("/{id}/publish")
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public CourseDetailsResponse publish(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return courseService.publish(id, user);
    }

    @PatchMapping("/{id}/archive")
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public CourseDetailsResponse archive(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return courseService.archive(id, user);
    }
}
