package com.route.lms.cohort.controller;

import com.route.lms.cohort.dto.ChangeCohortStatusRequest;
import com.route.lms.cohort.dto.CohortResponse;
import com.route.lms.cohort.dto.CreateCohortRequest;
import com.route.lms.cohort.service.CohortService;
import com.route.lms.cohort.service.GroupService;
import com.route.lms.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/cohorts")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminCohortController {

    private final CohortService cohortService;
    private final GroupService groupService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CohortResponse open(@Valid @RequestBody CreateCohortRequest request) {
        return cohortService.open(request);
    }

    @PatchMapping("/{id}/status")
    public CohortResponse changeStatus(@PathVariable Long id, @Valid @RequestBody ChangeCohortStatusRequest request,
                                       @AuthenticationPrincipal AuthenticatedUser user) {
        return groupService.changeStatus(id, request.status(), user);
    }
}
