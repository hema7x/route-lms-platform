package com.route.lms.notification.service;

import com.route.lms.common.error.ApiException;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.notification.dto.NotificationResponse;
import com.route.lms.notification.entity.Notification;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.event.NotificationCreated;
import com.route.lms.notification.repository.NotificationRepository;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notifications;
    private final EnrollmentRepository enrollments;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    @Transactional
    public void send(User user, NotificationType type, String text, String link) {
        String shown = text.length() > 500 ? text.substring(0, 499) + "…" : text;
        if (type == NotificationType.CHAT && notifications.existsByUserIdAndTextAndSeenFalse(user.getId(), shown)) {
            return;
        }
        notifications.save(Notification.builder().user(user).text(shown).link(link).build());
        if (wantsEmail(user, type)) {
            events.publishEvent(new NotificationCreated(user.getFullName(), user.getEmail(), shown, link));
        }
    }

    @Transactional
    public void sendToGroup(Long cohortId, NotificationType type, String text, String link) {
        enrollments.findMembers(cohortId).forEach(member -> send(member.getStudent(), type, text, link));
    }

    @Transactional
    public void sendToAdmins(NotificationType type, String text, String link) {
        users.findByRole(Role.ADMIN).forEach(admin -> send(admin, type, text, link));
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> latest(Long userId) {
        return notifications.findTop50ByUserIdOrderByIdDesc(userId).stream().map(NotificationResponse::from).toList();
    }

    @Transactional
    public void read(Long id, Long userId) {
        notifications.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOTIFICATION_NOT_FOUND",
                        "Notification not found"))
                .setSeen(true);
    }

    @Transactional
    public void readAll(Long userId) {
        notifications.readAllOf(userId);
    }

    private static boolean wantsEmail(User user, NotificationType type) {
        return switch (type) {
            case GRADE -> user.isEmailGrades();
            case NEWS -> user.isEmailNews();
            case POST -> user.isEmailPosts();
            case DUE -> user.isEmailDue();
            case CHAT, OTHER -> false;
        };
    }
}
