package com.route.lms.payment.service;

import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.service.CohortService;
import com.route.lms.common.error.ApiException;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.enrollment.service.EnrollmentService;
import com.route.lms.file.entity.StoredFile;
import com.route.lms.file.service.FileLinks;
import com.route.lms.file.service.FileService;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
import com.route.lms.payment.dto.CheckoutResponse;
import com.route.lms.payment.dto.PaymentResponse;
import com.route.lms.payment.dto.PaymentSettingsResponse;
import com.route.lms.payment.entity.Payment;
import com.route.lms.payment.entity.PaymentSettings;
import com.route.lms.payment.entity.PaymentStatus;
import com.route.lms.payment.repository.PaymentRepository;
import com.route.lms.payment.repository.PaymentSettingsRepository;
import com.route.lms.user.dto.PersonResponse;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final Set<String> IMAGES = Set.of("image/png", "image/jpeg", "image/webp");

    private final PaymentRepository payments;
    private final PaymentSettingsRepository settings;
    private final CohortService cohorts;
    private final EnrollmentService enrollments;
    private final UserRepository users;
    private final FileService files;
    private final FileLinks links;
    private final NotificationService notifications;

    @Transactional(readOnly = true)
    public List<PaymentResponse> list(AuthenticatedUser user) {
        Stream<Payment> visible = user.role() == Role.ADMIN
                ? Stream.concat(payments.findByStatusOrderByIdAsc(PaymentStatus.PENDING).stream(),
                payments.findTop100ByStatusNotOrderByReviewedAtDescIdDesc(PaymentStatus.PENDING).stream())
                : payments.findByStudentIdOrderByIdDesc(user.id()).stream();
        return visible.map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public long countToReview(AuthenticatedUser user) {
        return user.role() == Role.ADMIN ? payments.countByStatus(PaymentStatus.PENDING) : 0;
    }

    @Transactional(readOnly = true)
    public PaymentSettingsResponse settings() {
        return new PaymentSettingsResponse(instructions());
    }

    @Transactional
    public PaymentSettingsResponse saveSettings(String instructions) {
        settings.save(new PaymentSettings(PaymentSettings.ID, instructions.strip()));
        return new PaymentSettingsResponse(instructions.strip());
    }

    @Transactional(readOnly = true)
    public CheckoutResponse checkout(Long cohortId, Long studentId) {
        Cohort cohort = cohorts.get(cohortId);
        Payment last = payments.findFirstByStudentIdAndCohortIdOrderByIdDesc(studentId, cohortId).orElse(null);
        String instructions = instructions();
        String blocked = null;
        if (last == null || last.getStatus() == PaymentStatus.REJECTED) {
            try {
                requirePayable(cohort, studentId, instructions);
            } catch (ApiException e) {
                blocked = e.getMessage();
            }
        }
        return new CheckoutResponse(cohort.getId(), cohort.getName(), cohort.getMeets(), cohort.getStartDate(),
                cohort.getCourse().getId(), cohort.getCourse().getTitle(), cohort.getCourse().getPrice(),
                instructions, blocked, last == null ? null : response(last));
    }

    @Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 1)
    @Transactional
    public PaymentResponse send(Long cohortId, Long fileId, Long studentId) {
        Cohort cohort = cohorts.getForEnrollment(cohortId);
        if (payments.existsByStudentIdAndCohortIdAndStatus(studentId, cohortId, PaymentStatus.PENDING)) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_PENDING",
                    "You already sent a payment for this group. Wait for the review");
        }
        requirePayable(cohort, studentId, instructions());
        StoredFile file = files.claim(fileId, studentId);
        if (!IMAGES.contains(file.getContentType().toLowerCase(Locale.ROOT))) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "RECEIPT_NOT_IMAGE",
                    "Send the receipt as a JPG, PNG or WebP image");
        }
        User student = users.findById(studentId).orElseThrow();
        Payment payment = payments.save(Payment.builder().student(student).cohort(cohort)
                .amount(cohort.getCourse().getPrice()).file(file).build());
        notifications.sendToAdmins(NotificationType.OTHER, student.getFullName() + " sent a payment for "
                + cohort.getCourse().getTitle() + ".", "/payments");
        return response(payment);
    }

    @Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 1)
    @Transactional
    public PaymentResponse approve(Long id, Long adminId) {
        Payment payment = review(id, adminId, PaymentStatus.APPROVED);
        enrollments.enrollPaid(payment.getCohort().getId(), payment.getStudent().getId());
        notifications.send(payment.getStudent(), NotificationType.OTHER, "Your payment for "
                + payment.getCohort().getCourse().getTitle() + " is approved. You are in the group.",
                "/groups/" + payment.getCohort().getId());
        return response(payment);
    }

    @Transactional
    public PaymentResponse reject(Long id, String reason, Long adminId) {
        Payment payment = review(id, adminId, PaymentStatus.REJECTED);
        payment.setReason(reason.strip());
        notifications.send(payment.getStudent(), NotificationType.OTHER, "Your payment for "
                + payment.getCohort().getCourse().getTitle() + " was not accepted: " + payment.getReason(),
                "/pay/" + payment.getCohort().getId());
        return response(payment);
    }

    private Payment review(Long id, Long adminId, PaymentStatus status) {
        Payment payment = payments.findForUpdateById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                "PAYMENT_NOT_FOUND", "Payment not found"));
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_REVIEWED", "This payment is already reviewed");
        }
        payment.setStatus(status);
        payment.setReviewedBy(users.findById(adminId).orElseThrow());
        payment.setReviewedAt(LocalDateTime.now());
        return payment;
    }

    private void requirePayable(Cohort cohort, Long studentId, String instructions) {
        if (cohort.getCourse().getPrice().signum() == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "COURSE_IS_FREE", "This course is free. Enroll directly");
        }
        enrollments.requireCanJoin(cohort, studentId);
        if (instructions == null) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_NOT_READY",
                    "The administration has not added the transfer details yet");
        }
    }

    private String instructions() {
        return settings.findById(PaymentSettings.ID).map(PaymentSettings::getInstructions).orElse(null);
    }

    private PaymentResponse response(Payment payment) {
        Cohort cohort = payment.getCohort();
        User student = payment.getStudent();
        return new PaymentResponse(payment.getId(), PersonResponse.from(student), student.getEmail(),
                student.getPhone(), cohort.getId(), cohort.getName(), cohort.getCourse().getId(),
                cohort.getCourse().getTitle(), payment.getAmount(), links.link(payment.getFile()),
                payment.getStatus(), payment.getReason(),
                payment.getReviewedBy() == null ? null : payment.getReviewedBy().getFullName(),
                payment.getCreatedAt(), payment.getReviewedAt());
    }
}
