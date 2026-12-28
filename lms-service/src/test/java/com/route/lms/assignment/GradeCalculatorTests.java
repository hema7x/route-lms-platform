package com.route.lms.assignment;

import com.route.lms.assignment.entity.Assignment;
import com.route.lms.assignment.entity.Submission;
import com.route.lms.assignment.service.GradeCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Final grade = sum of the student's finalScores ÷ sum of all maxScores × 100. */
class GradeCalculatorTests {

    private final GradeCalculator calculator = new GradeCalculator();
    private final Assignment first = Assignment.builder().id(1L).maxScore(100).build();
    private final Assignment second = Assignment.builder().id(2L).maxScore(50).build();

    @Test
    void sumsAllAssignments() {
        assertGrade("80.00", List.of(first, second), graded(first, "90", "90"), graded(second, "30", "30"));
    }

    @Test
    void noSubmissionsIsZero() {
        assertGrade("0.00", List.of(first, second));
    }

    @Test
    void missingSubmissionCountsAsZero() {
        assertGrade("60.00", List.of(first, second), graded(first, "90", "90"));
    }

    @Test
    void ungradedSubmissionCountsAsZero() {
        assertGrade("60.00", List.of(first, second), graded(first, "90", "90"),
                Submission.builder().assignment(second).build());
    }

    @Test
    void lateSubmissionCountsWithItsPenalty() {
        assertGrade("72.00", List.of(first), graded(first, "80", "72"));
    }

    @Test
    void roundsHalfUpToTwoDecimals() {
        Assignment three = Assignment.builder().maxScore(3).build();
        assertGrade("33.33", List.of(three), graded(three, "1", "1"));
        assertGrade("66.67", List.of(three), graded(three, "2", "2"));
        Assignment eightHundred = Assignment.builder().maxScore(800).build();
        assertGrade("0.13", List.of(eightHundred), graded(eightHundred, "1", "1"));
    }

    @Test
    void cohortWithoutAssignmentsIsZero() {
        assertGrade("0.00", List.of());
    }

    private void assertGrade(String expected, List<Assignment> assignments, Submission... submissions) {
        assertThat(calculator.finalGrade(assignments, List.of(submissions))).isEqualTo(new BigDecimal(expected));
    }

    private static Submission graded(Assignment assignment, String score, String finalScore) {
        return Submission.builder().assignment(assignment).score(new BigDecimal(score))
                .finalScore(new BigDecimal(finalScore)).build();
    }
}
