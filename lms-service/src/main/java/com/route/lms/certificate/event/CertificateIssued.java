package com.route.lms.certificate.event;

import java.math.BigDecimal;

/** Published for each certificate when a cohort is closed. */
public record CertificateIssued(String verificationCode, String studentName, String courseTitle,
                                BigDecimal finalGrade) {
}
