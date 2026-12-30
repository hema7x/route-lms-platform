package com.route.lms.schedule.service;

import com.route.lms.assignment.repository.AssignmentRepository;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.cohort.repository.CohortRepository;
import com.route.lms.cohort.service.CohortAccess;
import com.route.lms.cohort.service.CohortService;
import com.route.lms.common.error.ApiException;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
import com.route.lms.schedule.dto.AnnouncementResponse;
import com.route.lms.schedule.dto.LiveClassRequest;
import com.route.lms.schedule.dto.LiveClassResponse;
import com.route.lms.schedule.dto.ScheduleEvent;
import com.route.lms.schedule.entity.Announcement;
import com.route.lms.schedule.entity.LiveClass;
import com.route.lms.schedule.repository.AnnouncementRepository;
import com.route.lms.schedule.repository.LiveClassRepository;
import com.route.lms.user.entity.Role;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ScheduleService {

    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ENGLISH);

    private final AnnouncementRepository announcements;
    private final LiveClassRepository liveClasses;
    private final AssignmentRepository assignments;
    private final CohortRepository cohorts;
    private final EnrollmentRepository enrollments;
    private final UserRepository users;
    private final CohortAccess access;
    private final CohortService cohortService;
    private final NotificationService notifications;

    @Transactional(readOnly = true)
    public List<AnnouncementResponse> latest(AuthenticatedUser user) {
        List<Long> ids = cohortsOf(user);
        return ids.isEmpty() ? List.of() : announcements.findByCohortIdInOrderByIdDesc(ids, Limit.of(5)).stream()
                .map(AnnouncementResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<AnnouncementResponse> announcements(Long cohortId, AuthenticatedUser user) {
        access.member(cohortId, user);
        return announcements.findByCohortIdInOrderByIdDesc(List.of(cohortId), Limit.of(100)).stream()
                .map(AnnouncementResponse::from).toList();
    }

    @Transactional
    public AnnouncementResponse announce(Long cohortId, String content, AuthenticatedUser user) {
        Cohort cohort = running(cohortId, user);
        Announcement announcement = announcements.save(Announcement.builder().cohort(cohort)
                .author(users.findById(user.id()).orElseThrow()).content(content.strip()).build());
        notifications.sendToGroup(cohortId, NotificationType.NEWS,
                "New announcement in " + cohort.getCourse().getTitle() + ".", "/groups/" + cohortId + "?tab=news");
        return AnnouncementResponse.from(announcement);
    }

    @Transactional(readOnly = true)
    public List<LiveClassResponse> liveClasses(Long cohortId, AuthenticatedUser user) {
        access.member(cohortId, user);
        return liveClasses.findByCohortIdInOrderByStartsAtAsc(List.of(cohortId)).stream()
                .map(LiveClassResponse::from).toList();
    }

    @Transactional
    public LiveClassResponse plan(Long cohortId, LiveClassRequest request, AuthenticatedUser user) {
        Cohort cohort = running(cohortId, user);
        LiveClass live = liveClasses.save(LiveClass.builder().cohort(cohort).title(request.title().strip())
                .startsAt(request.startsAt()).url(request.url()).build());
        notifications.sendToGroup(cohortId, NotificationType.NEWS, "Live class in " + cohort.getCourse().getTitle()
                + ": " + live.getTitle() + ", " + SHOWN.format(live.getStartsAt()) + ".", "/schedule");
        return LiveClassResponse.from(live);
    }

    @Transactional
    public void cancel(Long liveClassId, AuthenticatedUser user) {
        LiveClass live = liveClasses.findById(liveClassId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LIVE_CLASS_NOT_FOUND",
                        "Live class not found"));
        access.managed(live.getCohort().getId(), user);
        liveClasses.delete(live);
        notifications.sendToGroup(live.getCohort().getId(), NotificationType.NEWS,
                "Live class cancelled: " + live.getTitle() + ".", "/schedule");
    }

    @Transactional(readOnly = true)
    public List<ScheduleEvent> schedule(AuthenticatedUser user) {
        List<Long> ids = cohortsOf(user);
        if (ids.isEmpty()) {
            return List.of();
        }
        List<ScheduleEvent> events = new ArrayList<>();
        liveClasses.findByCohortIdInOrderByStartsAtAsc(ids).forEach(live -> events.add(new ScheduleEvent(
                live.getStartsAt(), ScheduleEvent.Kind.LIVE, live.getTitle(),
                live.getCohort().getCourse().getTitle(), false, live.getUrl(), null)));
        assignments.findByCohortIdInOrderByDueAtAsc(ids).forEach(assignment -> events.add(new ScheduleEvent(
                assignment.getDueAt(), ScheduleEvent.Kind.DUE, assignment.getTitle(),
                assignment.getCohort().getCourse().getTitle() + " assignment", false, null,
                user.role() == Role.ADMIN ? null : "/assignments/" + assignment.getId())));
        cohorts.findWithCourseByIdIn(ids).stream()
                .filter(c -> c.getStatus() == CohortStatus.OPEN || c.getStatus() == CohortStatus.IN_PROGRESS)
                .forEach(cohort -> {
                    String title = cohort.getCourse().getTitle();
                    events.add(new ScheduleEvent(cohort.getStartDate().atStartOfDay(), ScheduleEvent.Kind.GROUP,
                            title + " starts", cohort.getName(), true, null, null));
                    events.add(new ScheduleEvent(cohort.getEndDate().atStartOfDay(), ScheduleEvent.Kind.GROUP,
                            title + " ends", cohort.getName(), true, null, null));
                });
        events.sort(Comparator.comparing(ScheduleEvent::at));
        return events;
    }

    private Cohort running(Long cohortId, AuthenticatedUser user) {
        Cohort cohort = access.managed(cohortId, user);
        cohortService.requireNotEnded(cohort);
        return cohort;
    }

    private List<Long> cohortsOf(AuthenticatedUser user) {
        return switch (user.role()) {
            case STUDENT -> enrollments.findActiveCohortIds(user.id());
            case INSTRUCTOR -> cohorts.findTaughtBy(user.id()).stream().map(Cohort::getId).toList();
            case ADMIN -> cohorts.findAllWithCourse().stream().map(Cohort::getId).toList();
        };
    }
}
