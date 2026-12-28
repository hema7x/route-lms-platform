package com.route.lms.certificate.event;

import java.math.BigDecimal;

public record CertificateIssued(String verificationCode, String studentName, String studentEmail, String courseTitle,
                                BigDecimal finalGrade) {
}
