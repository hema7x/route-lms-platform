package com.route.lms.certificate.service;

import com.route.lms.assignment.entity.Assignment;
import com.route.lms.assignment.entity.Submission;
import com.route.lms.assignment.repository.AssignmentRepository;
import com.route.lms.assignment.repository.SubmissionRepository;
import com.route.lms.assignment.service.GradeCalculator;
import com.route.lms.certificate.dto.CloseCohortResponse;
import com.route.lms.certificate.entity.Certificate;
import com.route.lms.certificate.event.CertificateIssued;
import com.route.lms.certificate.repository.CertificateRepository;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.cohort.repository.CohortRepository;
import com.route.lms.common.error.ApiException;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CohortClosingService {

    private static final BigDecimal PASS_GRADE = BigDecimal.valueOf(60);

    private final CohortRepository cohorts;
    private final EnrollmentRepository enrollments;
    private final AssignmentRepository assignments;
    private final SubmissionRepository submissions;
    private final CertificateRepository certificates;
    private final GradeCalculator gradeCalculator;
    private final VerificationCodeGenerator codes;
    private final ApplicationEventPublisher events;
    private final NotificationService notifications;

    @Transactional
    public CloseCohortResponse close(Long cohortId) {
        Cohort cohort = cohorts.findForUpdateById(cohortId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COHORT_NOT_FOUND", "Cohort not found"));
        if (cohort.getStatus() != CohortStatus.IN_PROGRESS) {
            throw new ApiException(HttpStatus.CONFLICT, "COHORT_NOT_IN_PROGRESS",
                    "Only a cohort in progress can be closed");
        }
        List<Assignment> cohortAssignments = assignments.findByCohortId(cohortId);
        Map<Long, List<Submission>> submissionsByStudent = submissions.findByAssignmentCohortId(cohortId).stream()
                .collect(Collectors.groupingBy(submission -> submission.getStudent().getId()));
        List<Enrollment> active = enrollments.findByCohortIdAndStatus(cohortId, EnrollmentStatus.ACTIVE);

        int passed = 0;
        for (Enrollment enrollment : active) {
            BigDecimal grade = gradeCalculator.finalGrade(cohortAssignments,
                    submissionsByStudent.getOrDefault(enrollment.getStudent().getId(), List.of()));
            enrollment.setFinalGrade(grade);
            if (grade.compareTo(PASS_GRADE) >= 0) {
                enrollment.setStatus(EnrollmentStatus.PASSED);
                issueCertificate(enrollment);
                passed++;
            } else {
                enrollment.setStatus(EnrollmentStatus.FAILED);
                notifications.send(enrollment.getStudent(), NotificationType.GRADE,
                        cohort.getCourse().getTitle() + " has ended. Your final grade is " + grade + ".", "/home");
            }
        }
        cohort.setStatus(CohortStatus.COMPLETED);
        return new CloseCohortResponse(cohortId, cohort.getStatus(), passed, active.size() - passed);
    }

    private void issueCertificate(Enrollment enrollment) {
        String title = enrollment.getCohort().getCourse().getTitle();
        Certificate certificate = certificates.save(Certificate.builder()
                .enrollment(enrollment)
                .verificationCode(codes.generate())
                .finalGrade(enrollment.getFinalGrade())
                .build());
        notifications.send(enrollment.getStudent(), NotificationType.OTHER, "You passed " + title + " with "
                + enrollment.getFinalGrade() + ". Your certificate is ready.",
                "/certificates/" + certificate.getVerificationCode());
        events.publishEvent(new CertificateIssued(certificate.getVerificationCode(),
                enrollment.getStudent().getFullName(), enrollment.getStudent().getEmail(),
                enrollment.getCohort().getCourse().getTitle(),
                certificate.getFinalGrade()));
    }
}
