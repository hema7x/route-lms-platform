package com.route.lms.common.security;

import com.route.lms.user.entity.Role;

/** The logged-in user, read from the access token. Get it with {@code @AuthenticationPrincipal}. */
public record AuthenticatedUser(Long id, Role role) {
}
