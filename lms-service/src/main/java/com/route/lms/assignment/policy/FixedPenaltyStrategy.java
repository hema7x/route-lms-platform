package com.route.lms.assignment.policy;

import com.route.lms.assignment.entity.Assignment;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component("fixedPenalty")
public class FixedPenaltyStrategy implements LatePolicyStrategy {

    @Override
    public void checkLateSubmission() {
        // Accepted. The penalty is applied when the submission is graded.
    }

    @Override
    public BigDecimal penalize(BigDecimal score, Assignment assignment) {
        BigDecimal keptPercent = BigDecimal.valueOf(100L - assignment.getPenaltyPercent());
        return score.multiply(keptPercent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }
}
