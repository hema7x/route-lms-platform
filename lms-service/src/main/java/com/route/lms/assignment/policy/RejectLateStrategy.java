package com.route.lms.assignment.policy;

import com.route.lms.assignment.entity.Assignment;
import com.route.lms.common.error.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component("rejectLate")
public class RejectLateStrategy implements LatePolicyStrategy {

    @Override
    public void checkLateSubmission() {
        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "DEADLINE_PASSED",
                "The deadline has passed and this assignment does not accept late submissions");
    }

    /** Never needed in practice: this policy accepts no late submission. */
    @Override
    public BigDecimal penalize(BigDecimal score, Assignment assignment) {
        return score;
    }
}
