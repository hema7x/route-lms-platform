package com.route.lms.user.dto;

import com.route.lms.common.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ChangePasswordRequest(@NotBlank String currentPassword, @NotNull @StrongPassword String newPassword) {

    @Override
    public String toString() {
        return "ChangePasswordRequest[]";
    }
}
