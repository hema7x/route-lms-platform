package com.route.lms.notification.service;

import com.route.lms.assignment.repository.SubmissionRepository;
import com.route.lms.chat.service.ChatService;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.notification.dto.BadgesResponse;
import com.route.lms.notification.repository.NotificationRepository;
import com.route.lms.payment.service.PaymentService;
import com.route.lms.support.service.SupportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BadgeService {

    private final NotificationRepository notifications;
    private final EnrollmentRepository enrollments;
    private final SubmissionRepository submissions;
    private final ChatService chat;
    private final SupportService support;
    private final PaymentService payments;

    @Transactional(readOnly = true)
    public BadgesResponse of(AuthenticatedUser user) {
        long assignments = switch (user.role()) {
            case STUDENT -> enrollments.countAssignmentsToSubmit(user.id());
            case INSTRUCTOR -> submissions.countToGrade(user.id());
            case ADMIN -> 0;
        };
        return new BadgesResponse(notifications.countByUserIdAndSeenFalse(user.id()), assignments,
                chat.unreadGroups(user), support.countToAnswer(user), payments.countToReview(user));
    }
}
