package com.route.lms.enrollment.controller;

import com.route.lms.common.dto.PageQuery;
import com.route.lms.common.dto.PageResponse;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.enrollment.dto.EnrollmentResponse;
import com.route.lms.enrollment.dto.LeaderboardEntry;
import com.route.lms.enrollment.dto.LessonProgressResponse;
import com.route.lms.enrollment.dto.MyEnrollmentResponse;
import com.route.lms.enrollment.dto.RosterEntryResponse;
import com.route.lms.enrollment.service.EnrollmentService;
import com.route.lms.enrollment.service.LeaderboardService;
import com.route.lms.enrollment.service.LessonProgressService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class EnrollmentController {

    private final EnrollmentService enrollmentService;
    private final LessonProgressService lessonProgressService;
    private final LeaderboardService leaderboardService;

    @PostMapping("/cohorts/{id}/enrollments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STUDENT')")
    public EnrollmentResponse enroll(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return enrollmentService.enroll(id, user.id());
    }

    @DeleteMapping("/enrollments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('STUDENT')")
    public void withdraw(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        enrollmentService.withdraw(id, user.id());
    }

    @PostMapping("/enrollments/{id}/lessons/{lessonId}/complete")
    @PreAuthorize("hasRole('STUDENT')")
    public LessonProgressResponse completeLesson(@PathVariable Long id, @PathVariable Long lessonId,
                                                 @AuthenticationPrincipal AuthenticatedUser user) {
        return lessonProgressService.complete(id, lessonId, user.id());
    }

    @GetMapping("/enrollments/me")
    @PreAuthorize("hasRole('STUDENT')")
    public List<MyEnrollmentResponse> mine(@AuthenticationPrincipal AuthenticatedUser user) {
        return enrollmentService.mine(user.id());
    }

    @GetMapping("/cohorts/{id}/leaderboard")
    public List<LeaderboardEntry> leaderboard(@PathVariable Long id,
                                              @AuthenticationPrincipal AuthenticatedUser user) {
        return leaderboardService.top(id, user);
    }

    @GetMapping("/admin/cohorts/{id}/enrollments")
    @PreAuthorize("hasAnyRole('INSTRUCTOR', 'ADMIN')")
    public PageResponse<RosterEntryResponse> roster(@PathVariable Long id, @Valid @ParameterObject PageQuery page,
                                                    @AuthenticationPrincipal AuthenticatedUser user) {
        return enrollmentService.roster(id, page, user);
    }
}
