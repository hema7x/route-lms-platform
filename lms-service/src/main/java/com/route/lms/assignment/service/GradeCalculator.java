package com.route.lms.assignment.service;

import com.route.lms.assignment.entity.Assignment;
import com.route.lms.assignment.entity.Submission;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

@Component
public class GradeCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /**
     * Sum of the student's final scores ÷ sum of the maximum scores of all assignments × 100. Missing and
     * ungraded submissions count as 0. Without assignments the grade is 0.
     */
    public BigDecimal finalGrade(List<Assignment> cohortAssignments, List<Submission> studentSubmissions) {
        BigDecimal possible = cohortAssignments.stream()
                .map(assignment -> BigDecimal.valueOf(assignment.getMaxScore()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (possible.signum() == 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal earned = studentSubmissions.stream()
                .map(Submission::getFinalScore)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        // Multiply first, so the result is rounded only once.
        return earned.multiply(HUNDRED).divide(possible, 2, RoundingMode.HALF_UP);
    }
}
