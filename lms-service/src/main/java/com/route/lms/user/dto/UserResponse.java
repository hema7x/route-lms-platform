package com.route.lms.user.dto;

import com.route.lms.user.entity.AccountStatus;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;

import java.time.LocalDateTime;

public record UserResponse(Long id, String fullName, String email, String phone, Role role, LocalDateTime createdAt,
                           AccountStatus status, String bio, String photoUrl, EmailPreferences emails) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(), user.getRole(),
                user.getCreatedAt(), user.getStatus(), user.getBio(), PersonResponse.photoUrl(user),
                new EmailPreferences(user.isEmailGrades(), user.isEmailNews(), user.isEmailPosts(),
                        user.isEmailDue()));
    }
}
