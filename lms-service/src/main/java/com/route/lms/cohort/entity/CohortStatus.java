package com.route.lms.cohort.entity;

public enum CohortStatus {
    OPEN, IN_PROGRESS, COMPLETED, CANCELLED;

    /** The changes an admin can make by hand. COMPLETED is reached only by closing the cohort. */
    public boolean canChangeTo(CohortStatus next) {
        return switch (next) {
            case IN_PROGRESS -> this == OPEN;
            case CANCELLED -> this == OPEN || this == IN_PROGRESS;
            case OPEN, COMPLETED -> false;
        };
    }
}
