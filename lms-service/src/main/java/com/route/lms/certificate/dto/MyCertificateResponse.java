package com.route.lms.certificate.dto;

import com.route.lms.certificate.entity.Certificate;
import com.route.lms.course.entity.CourseArt;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MyCertificateResponse(String code, String courseTitle, String art, BigDecimal finalGrade,
                                    LocalDateTime issuedAt) {

    public static MyCertificateResponse from(Certificate certificate) {
        var course = certificate.getEnrollment().getCohort().getCourse();
        return new MyCertificateResponse(certificate.getVerificationCode(), course.getTitle(), CourseArt.of(course),
                certificate.getFinalGrade(), certificate.getIssuedAt());
    }
}
