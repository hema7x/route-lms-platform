package com.route.lms.enrollment.service;

import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.service.CohortService;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.enrollment.dto.LeaderboardEntry;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class LeaderboardService {

    private static final int SIZE = 10;
    private static final Comparator<Enrollment> BEST_FIRST =
            Comparator.comparing(Enrollment::getFinalGrade).reversed()
                    .thenComparing(enrollment -> enrollment.getStudent().getFullName());

    private final EnrollmentRepository enrollments;
    private final CohortService cohortService;

    /** Empty until the cohort is closed, because the final grades are computed then. */
    @Transactional(readOnly = true)
    public List<LeaderboardEntry> top(Long cohortId, AuthenticatedUser user) {
        Cohort cohort = cohortService.get(cohortId);
        if (!user.canManageCourseOf(cohort.getCourse().getInstructor().getId())
                && !enrollments.existsByStudentIdAndCohortIdAndStatusNot(user.id(), cohortId,
                EnrollmentStatus.WITHDRAWN)) {
            throw new AccessDeniedException("Not a member of cohort " + cohortId);
        }
        List<Enrollment> best = enrollments.findByCohortIdAndFinalGradeIsNotNull(cohortId).stream()
                .sorted(BEST_FIRST).limit(SIZE).toList();
        return IntStream.range(0, best.size())
                .mapToObj(i -> new LeaderboardEntry(i + 1, best.get(i).getStudent().getFullName(),
                        best.get(i).getFinalGrade()))
                .toList();
    }
}
