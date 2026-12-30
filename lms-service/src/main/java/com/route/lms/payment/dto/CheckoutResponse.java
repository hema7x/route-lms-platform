package com.route.lms.payment.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CheckoutResponse(Long cohortId, String cohortName, String meets, LocalDate startDate, Long courseId,
                               String courseTitle, BigDecimal amount, String instructions, String blocked,
                               PaymentResponse payment) {
}
