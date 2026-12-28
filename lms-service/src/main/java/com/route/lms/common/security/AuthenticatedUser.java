package com.route.lms.common.security;

import com.route.lms.user.entity.Role;

/** The logged-in user, read from the access token. Get it with {@code @AuthenticationPrincipal}. */
public record AuthenticatedUser(Long id, Role role) {

    /** A course and its cohorts are managed by the course's instructor and by admins. */
    public boolean canManageCourseOf(Long instructorId) {
        return role == Role.ADMIN || id.equals(instructorId);
    }
}
