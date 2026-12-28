package com.route.lms.certificate.dto;

import com.route.lms.certificate.entity.Certificate;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Public, so it holds only what proves the certificate. */
public record CertificateResponse(String studentName, String courseTitle, BigDecimal finalGrade,
                                  LocalDateTime issuedAt) {

    public static CertificateResponse from(Certificate certificate) {
        var enrollment = certificate.getEnrollment();
        return new CertificateResponse(enrollment.getStudent().getFullName(),
                enrollment.getCohort().getCourse().getTitle(), certificate.getFinalGrade(),
                certificate.getIssuedAt());
    }
}
