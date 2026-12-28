package com.route.lms.report.dto;

import java.math.BigDecimal;

public record CohortReportRow(Long cohortId, String courseTitle, String cohortName, int enrolledCount,
                              int passedCount, BigDecimal averageFinalGrade) {
}
