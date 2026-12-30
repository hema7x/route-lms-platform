package com.route.lms.course.controller;

import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.course.dto.CourseOverviewResponse;
import com.route.lms.course.dto.CourseSummaryResponse;
import com.route.lms.course.dto.InstructorResponse;
import com.route.lms.course.dto.ReviewRequest;
import com.route.lms.course.dto.ReviewResponse;
import com.route.lms.course.service.CourseOverviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CourseOverviewController {

    private final CourseOverviewService overviewService;

    @GetMapping("/courses/{id}/overview")
    public CourseOverviewResponse overview(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return overviewService.overview(id, user);
    }

    @PostMapping("/courses/{id}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STUDENT')")
    public ReviewResponse review(@PathVariable Long id, @Valid @RequestBody ReviewRequest request,
                                 @AuthenticationPrincipal AuthenticatedUser user) {
        return overviewService.review(id, request, user);
    }

    @PutMapping("/courses/{id}/saved")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('STUDENT')")
    public void save(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        overviewService.save(id, user);
    }

    @DeleteMapping("/courses/{id}/saved")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('STUDENT')")
    public void forget(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        overviewService.forget(id, user);
    }

    @GetMapping("/instructors/{id}")
    public InstructorResponse instructor(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return overviewService.instructor(id, user.id());
    }

    @GetMapping("/teaching/courses")
    @PreAuthorize("hasRole('INSTRUCTOR')")
    public List<CourseSummaryResponse> taught(@AuthenticationPrincipal AuthenticatedUser user) {
        return overviewService.taughtBy(user.id());
    }

    @GetMapping("/admin/courses")
    @PreAuthorize("hasRole('ADMIN')")
    public List<CourseSummaryResponse> all(@AuthenticationPrincipal AuthenticatedUser user) {
        return overviewService.all(user.id());
    }
}
