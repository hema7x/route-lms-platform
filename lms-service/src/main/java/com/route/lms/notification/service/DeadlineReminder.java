package com.route.lms.notification.service;

import com.route.lms.assignment.entity.Assignment;
import com.route.lms.assignment.repository.AssignmentRepository;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.notification.entity.NotificationType;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class DeadlineReminder {

    private final AssignmentRepository assignments;
    private final EnrollmentRepository enrollments;
    private final NotificationService notifications;

    @Scheduled(cron = "0 0 9 * * *")
    @Transactional
    public void remind() {
        LocalDateTime tomorrow = LocalDateTime.now().toLocalDate().plusDays(1).atStartOfDay();
        for (Assignment assignment : assignments.findDueBetween(tomorrow, tomorrow.plusDays(1))) {
            enrollments.findMembersWithoutSubmission(assignment.getCohort().getId(), assignment.getId())
                    .forEach(member -> notifications.send(member.getStudent(), NotificationType.DUE,
                            assignment.getTitle() + " is due tomorrow.", "/assignments/" + assignment.getId()));
        }
    }
}
