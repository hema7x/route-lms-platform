package com.route.lms.assignment.policy;

import com.route.lms.assignment.entity.Assignment;

import java.math.BigDecimal;

public interface LatePolicyStrategy {

    void checkLateSubmission();

    BigDecimal penalize(BigDecimal score, Assignment assignment);
}
