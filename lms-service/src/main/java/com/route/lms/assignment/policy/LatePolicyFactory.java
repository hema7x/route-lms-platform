package com.route.lms.assignment.policy;

import com.route.lms.assignment.entity.LatePolicy;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.Map;

/** Picks the strategy of a policy (Factory pattern). */
@Component
public class LatePolicyFactory {

    private final Map<LatePolicy, LatePolicyStrategy> strategies;

    public LatePolicyFactory(@Qualifier("rejectLate") LatePolicyStrategy rejectLate,
                             @Qualifier("fixedPenalty") LatePolicyStrategy fixedPenalty) {
        strategies = Map.of(
                LatePolicy.REJECT_LATE, rejectLate,
                LatePolicy.FIXED_PENALTY, fixedPenalty);
    }

    public LatePolicyStrategy get(LatePolicy policy) {
        return strategies.get(policy);
    }
}
