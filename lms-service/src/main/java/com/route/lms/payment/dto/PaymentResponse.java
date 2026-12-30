package com.route.lms.payment.dto;

import com.route.lms.file.dto.FileResponse;
import com.route.lms.payment.entity.PaymentStatus;
import com.route.lms.user.dto.PersonResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(Long id, PersonResponse student, String email, String phone, Long cohortId,
                              String cohortName, Long courseId, String courseTitle, BigDecimal amount,
                              FileResponse receipt, PaymentStatus status, String reason, String reviewedBy,
                              LocalDateTime createdAt, LocalDateTime reviewedAt) {
}
