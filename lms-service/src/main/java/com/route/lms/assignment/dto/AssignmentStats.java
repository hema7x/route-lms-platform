package com.route.lms.assignment.dto;

import java.math.BigDecimal;

public record AssignmentStats(int members, int submitted, int waiting, BigDecimal average, BigDecimal median,
                              BigDecimal highest, String highestName, BigDecimal lowest, String lowestName) {
}
