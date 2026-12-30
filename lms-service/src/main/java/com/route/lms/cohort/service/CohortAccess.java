package com.route.lms.cohort.service;

import com.route.lms.cohort.entity.Cohort;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.lesson.service.LessonAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CohortAccess {

    private final CohortService cohorts;
    private final EnrollmentRepository enrollments;

    @Transactional(readOnly = true)
    public Cohort managed(Long cohortId, AuthenticatedUser user) {
        Cohort cohort = cohorts.get(cohortId);
        if (!user.canManageCourseOf(cohort.getCourse().getInstructor().getId())) {
            throw new AccessDeniedException("Not the instructor of cohort " + cohortId);
        }
        return cohort;
    }

    @Transactional(readOnly = true)
    public Cohort member(Long cohortId, AuthenticatedUser user) {
        Cohort cohort = cohorts.get(cohortId);
        if (!user.canManageCourseOf(cohort.getCourse().getInstructor().getId())) {
            LessonAccess.requireNotPaused(enrollments.findByStudentIdAndCohortId(user.id(), cohortId)
                    .filter(e -> e.getStatus() != EnrollmentStatus.WITHDRAWN)
                    .orElseThrow(() -> new AccessDeniedException("Not a member of cohort " + cohortId)));
        }
        return cohort;
    }
}
