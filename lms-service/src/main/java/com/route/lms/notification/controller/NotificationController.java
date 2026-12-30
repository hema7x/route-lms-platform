package com.route.lms.notification.controller;

import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.notification.dto.BadgesResponse;
import com.route.lms.notification.dto.NotificationResponse;
import com.route.lms.notification.service.BadgeService;
import com.route.lms.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
public class NotificationController {

    private final NotificationService notificationService;
    private final BadgeService badgeService;

    @GetMapping("/notifications")
    public List<NotificationResponse> latest(@AuthenticationPrincipal AuthenticatedUser user) {
        return notificationService.latest(user.id());
    }

    @PostMapping("/notifications/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        notificationService.read(id, user.id());
    }

    @PostMapping("/notifications/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readAll(@AuthenticationPrincipal AuthenticatedUser user) {
        notificationService.readAll(user.id());
    }

    @GetMapping("/badges")
    public BadgesResponse badges(@AuthenticationPrincipal AuthenticatedUser user) {
        return badgeService.of(user);
    }
}
