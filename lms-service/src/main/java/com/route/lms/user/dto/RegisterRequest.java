package com.route.lms.user.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.route.lms.common.validation.EgyptianMobile;
import com.route.lms.common.validation.StrongPassword;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotNull @Pattern(regexp = "\\s*\\S.{1,98}\\S\\s*", message = "must have 3 to 100 characters") String fullName,
        @NotBlank @Email @Size(max = 255) String email,
        @NotNull @StrongPassword String password,
        @EgyptianMobile String phone,
        Boolean teacher,
        @Size(max = 300) String bio) {

    public RegisterRequest {
        teacher = teacher != null && teacher;
        bio = bio == null ? null : bio.strip();
    }

    @JsonIgnore
    @AssertTrue(message = "an instructor application needs a bio of at least 20 characters")
    public boolean isApplicationComplete() {
        return !teacher || bio != null && bio.length() >= 20;
    }

    public CreateUserRequest account() {
        return new CreateUserRequest(fullName, email, password, phone);
    }

    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + "]";
    }
}
