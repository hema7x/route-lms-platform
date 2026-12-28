package com.route.lms.common.security;

import com.route.lms.user.entity.Role;

public record AuthenticatedUser(Long id, Role role) {

    public boolean canManageCourseOf(Long instructorId) {
        return role == Role.ADMIN || id.equals(instructorId);
    }
}
