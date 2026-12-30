package com.route.lms.course.controller;

import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.course.dto.TeachingHomeResponse;
import com.route.lms.course.service.TeachingHomeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/teaching/home")
@RequiredArgsConstructor
public class TeachingHomeController {

    private final TeachingHomeService homeService;

    @GetMapping
    @PreAuthorize("hasRole('INSTRUCTOR')")
    public TeachingHomeResponse home(@AuthenticationPrincipal AuthenticatedUser user) {
        return homeService.of(user.id());
    }
}
