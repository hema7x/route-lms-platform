package com.route.lms.enrollment.dto;

import java.math.BigDecimal;

public record LeaderboardEntry(int rank, String studentName, BigDecimal finalGrade, boolean me) {
}
