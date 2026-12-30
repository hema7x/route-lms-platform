package com.route.lms.cohort.controller;

import com.route.lms.certificate.dto.CloseCohortResponse;
import com.route.lms.cohort.dto.ChangeCohortStatusRequest;
import com.route.lms.cohort.dto.CohortResponse;
import com.route.lms.cohort.dto.CreateCohortRequest;
import com.route.lms.cohort.dto.GroupResponse;
import com.route.lms.cohort.service.GroupService;
import com.route.lms.common.security.AuthenticatedUser;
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
@RequestMapping("/api/v1/cohorts")
@RequiredArgsConstructor
public class GroupController {

    private static final String INSTRUCTOR_OR_ADMIN = "hasAnyRole('INSTRUCTOR', 'ADMIN')";

    private final GroupService groupService;

    @GetMapping
    public List<GroupResponse> mine(@AuthenticationPrincipal AuthenticatedUser user) {
        return groupService.mine(user);
    }

    @GetMapping("/{id}")
    public GroupResponse one(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return groupService.one(id, user);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public CohortResponse open(@Valid @RequestBody CreateCohortRequest request,
                               @AuthenticationPrincipal AuthenticatedUser user) {
        return groupService.open(request, user);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public CohortResponse changeStatus(@PathVariable Long id, @Valid @RequestBody ChangeCohortStatusRequest request,
                                       @AuthenticationPrincipal AuthenticatedUser user) {
        return groupService.changeStatus(id, request.status(), user);
    }

    @PostMapping("/{id}/close")
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public CloseCohortResponse close(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return groupService.close(id, user);
    }
}
