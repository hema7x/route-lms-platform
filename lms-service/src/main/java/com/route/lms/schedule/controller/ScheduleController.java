package com.route.lms.schedule.controller;

import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.lesson.dto.TextRequest;
import com.route.lms.schedule.dto.AnnouncementResponse;
import com.route.lms.schedule.dto.LiveClassRequest;
import com.route.lms.schedule.dto.LiveClassResponse;
import com.route.lms.schedule.dto.ScheduleEvent;
import com.route.lms.schedule.service.ScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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
public class ScheduleController {

    private static final String INSTRUCTOR_OR_ADMIN = "hasAnyRole('INSTRUCTOR', 'ADMIN')";

    private final ScheduleService scheduleService;

    @GetMapping("/schedule")
    public List<ScheduleEvent> schedule(@AuthenticationPrincipal AuthenticatedUser user) {
        return scheduleService.schedule(user);
    }

    @GetMapping("/announcements")
    public List<AnnouncementResponse> latest(@AuthenticationPrincipal AuthenticatedUser user) {
        return scheduleService.latest(user);
    }

    @GetMapping("/cohorts/{id}/announcements")
    public List<AnnouncementResponse> announcements(@PathVariable Long id,
                                                    @AuthenticationPrincipal AuthenticatedUser user) {
        return scheduleService.announcements(id, user);
    }

    @PostMapping("/cohorts/{id}/announcements")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public AnnouncementResponse announce(@PathVariable Long id, @Valid @RequestBody TextRequest request,
                                         @AuthenticationPrincipal AuthenticatedUser user) {
        return scheduleService.announce(id, request.content(), user);
    }

    @GetMapping("/cohorts/{id}/live-classes")
    public List<LiveClassResponse> liveClasses(@PathVariable Long id,
                                               @AuthenticationPrincipal AuthenticatedUser user) {
        return scheduleService.liveClasses(id, user);
    }

    @PostMapping("/cohorts/{id}/live-classes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public LiveClassResponse plan(@PathVariable Long id, @Valid @RequestBody LiveClassRequest request,
                                  @AuthenticationPrincipal AuthenticatedUser user) {
        return scheduleService.plan(id, request, user);
    }

    @DeleteMapping("/live-classes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public void cancel(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        scheduleService.cancel(id, user);
    }
}
