package com.route.lms.enrollment.controller;

import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.enrollment.dto.AccessRequest;
import com.route.lms.enrollment.dto.AddStudentRequest;
import com.route.lms.enrollment.dto.LearningItem;
import com.route.lms.enrollment.dto.LearningVideo;
import com.route.lms.enrollment.dto.StudentEntry;
import com.route.lms.enrollment.dto.StudentPageResponse;
import com.route.lms.enrollment.service.LearningService;
import com.route.lms.enrollment.service.StudentsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class StudentsController {

    private static final String INSTRUCTOR_OR_ADMIN = "hasAnyRole('INSTRUCTOR', 'ADMIN')";

    private final StudentsService studentsService;
    private final LearningService learningService;

    @GetMapping("/learning")
    @PreAuthorize("hasRole('STUDENT')")
    public List<LearningItem> learning(@AuthenticationPrincipal AuthenticatedUser user) {
        return learningService.of(user.id());
    }

    @GetMapping("/learning/videos")
    @PreAuthorize("hasRole('STUDENT')")
    public List<LearningVideo> videos(@AuthenticationPrincipal AuthenticatedUser user) {
        return learningService.videosOf(user.id());
    }

    @GetMapping("/students")
    @PreAuthorize("hasRole('INSTRUCTOR')")
    public List<StudentEntry> all(@AuthenticationPrincipal AuthenticatedUser user) {
        return studentsService.ofInstructor(user.id());
    }

    @GetMapping("/students/{id}")
    @PreAuthorize("hasRole('INSTRUCTOR')")
    public StudentPageResponse student(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return studentsService.student(id, user.id());
    }

    @GetMapping("/cohorts/{id}/students")
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public List<StudentEntry> ofCohort(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return studentsService.ofCohort(id, user);
    }

    @PostMapping("/cohorts/{id}/students")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public StudentEntry add(@PathVariable Long id, @Valid @RequestBody AddStudentRequest request,
                            @AuthenticationPrincipal AuthenticatedUser user) {
        return studentsService.add(id, request.email(), user);
    }

    @PostMapping("/enrollments/{id}/remove")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public void remove(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        studentsService.remove(id, user);
    }

    @PatchMapping("/enrollments/{id}/access")
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public StudentEntry access(@PathVariable Long id, @Valid @RequestBody AccessRequest request,
                               @AuthenticationPrincipal AuthenticatedUser user) {
        return studentsService.setAccess(id, request.active(), user);
    }
}
