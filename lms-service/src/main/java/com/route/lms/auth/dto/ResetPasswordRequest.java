package com.route.lms.auth.dto;

import com.route.lms.common.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ResetPasswordRequest(@NotBlank String token, @NotNull @StrongPassword String password) {

    @Override
    public String toString() {
        return "ResetPasswordRequest[]";
    }
}
