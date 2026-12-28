package com.route.lms.assignment.controller;

import com.route.lms.assignment.dto.AssignmentResponse;
import com.route.lms.assignment.dto.CreateAssignmentRequest;
import com.route.lms.assignment.dto.GradeRequest;
import com.route.lms.assignment.dto.SubmissionResponse;
import com.route.lms.assignment.dto.SubmitRequest;
import com.route.lms.assignment.service.AssignmentService;
import com.route.lms.assignment.service.SubmissionService;
import com.route.lms.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AssignmentController {

    private final AssignmentService assignmentService;
    private final SubmissionService submissionService;

    @PostMapping("/cohorts/{id}/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('INSTRUCTOR')")
    public AssignmentResponse create(@PathVariable Long id, @Valid @RequestBody CreateAssignmentRequest request,
                                     @AuthenticationPrincipal AuthenticatedUser user) {
        return assignmentService.create(id, request, user.id());
    }

    @PostMapping("/assignments/{id}/submissions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STUDENT')")
    public SubmissionResponse submit(@PathVariable Long id, @Valid @RequestBody SubmitRequest request,
                                     @AuthenticationPrincipal AuthenticatedUser user) {
        return submissionService.submit(id, request, user.id());
    }

    @GetMapping("/submissions/{id}")
    public SubmissionResponse view(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return submissionService.view(id, user);
    }

    @PutMapping("/submissions/{id}/grade")
    @PreAuthorize("hasRole('INSTRUCTOR')")
    public SubmissionResponse grade(@PathVariable Long id, @Valid @RequestBody GradeRequest request,
                                    @AuthenticationPrincipal AuthenticatedUser user) {
        return submissionService.grade(id, request, user.id());
    }
}
