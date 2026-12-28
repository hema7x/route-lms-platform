package com.route.lms.assignment.policy;

import com.route.lms.assignment.entity.Assignment;

import java.math.BigDecimal;

/** What happens to a late submission. One implementation per {@code LatePolicy} (Strategy pattern). */
public interface LatePolicyStrategy {

    /** Called when a submission is late. Throws if the policy does not accept it. */
    void checkLateSubmission();

    /** The score of a late submission after the penalty. */
    BigDecimal penalize(BigDecimal score, Assignment assignment);
}
