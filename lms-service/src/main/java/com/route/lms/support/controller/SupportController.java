package com.route.lms.support.controller;

import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.support.dto.ReplyRequest;
import com.route.lms.support.dto.SupportRequest;
import com.route.lms.support.dto.SupportResponse;
import com.route.lms.support.service.SupportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('STUDENT', 'INSTRUCTOR', 'ADMIN')")
public class SupportController {

    private final SupportService supportService;

    @GetMapping
    public List<SupportResponse> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return supportService.list(user);
    }

    @GetMapping("/{id}")
    public SupportResponse one(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return supportService.one(id, user);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STUDENT')")
    public SupportResponse send(@Valid @RequestBody SupportRequest request,
                                @AuthenticationPrincipal AuthenticatedUser user) {
        return supportService.send(request, user);
    }

    @PostMapping("/{id}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    public SupportResponse reply(@PathVariable Long id, @Valid @RequestBody ReplyRequest request,
                                 @AuthenticationPrincipal AuthenticatedUser user) {
        return supportService.reply(id, request.content(), user);
    }

    @PostMapping("/{id}/solve")
    public SupportResponse solve(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return supportService.solve(id, user);
    }
}
