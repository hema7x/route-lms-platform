package com.route.lms.user.dto;

import com.route.lms.common.validation.EgyptianMobile;
import com.route.lms.common.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Has no role on purpose: the endpoint decides it, never the client. */
public record CreateUserRequest(
        @NotNull @Pattern(regexp = "\\s*\\S.{1,98}\\S\\s*", message = "must have 3 to 100 characters") String fullName,
        @NotBlank @Email @Size(max = 255) String email,
        @NotNull @StrongPassword String password,
        @EgyptianMobile String phone) {

    /** Records print every field by default; the password must never reach a log. */
    @Override
    public String toString() {
        return "CreateUserRequest[email=" + email + "]";
    }
}
