package com.route.lms.assignment.service;

import com.route.lms.assignment.dto.AssignmentResponse;
import com.route.lms.assignment.dto.CreateAssignmentRequest;
import com.route.lms.assignment.entity.Assignment;
import com.route.lms.assignment.entity.LatePolicy;
import com.route.lms.assignment.repository.AssignmentRepository;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.service.CohortService;
import com.route.lms.file.service.FileService;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AssignmentService {

    private final AssignmentRepository assignments;
    private final CohortService cohortService;
    private final FileService files;
    private final NotificationService notifications;

    @Transactional
    public AssignmentResponse create(Long cohortId, CreateAssignmentRequest request, Long instructorId) {
        Cohort cohort = cohortService.get(cohortId);
        if (!cohort.getCourse().getInstructor().getId().equals(instructorId)) {
            throw new AccessDeniedException("Not the instructor of cohort " + cohortId);
        }
        cohortService.requireNotEnded(cohort);
        Assignment assignment = assignments.save(Assignment.builder()
                .cohort(cohort)
                .title(request.title().strip())
                .description(request.description())
                .maxScore(request.maxScore())
                .dueAt(request.dueAt())
                .latePolicy(request.latePolicy())
                .penaltyPercent(request.latePolicy() == LatePolicy.FIXED_PENALTY ? request.penaltyPercent() : null)
                .file(files.claim(request.fileId(), instructorId))
                .build());
        notifications.sendToGroup(cohortId, NotificationType.NEWS, "New assignment: " + assignment.getTitle() + ".",
                "/assignments/" + assignment.getId());
        return AssignmentResponse.from(assignment);
    }
}
