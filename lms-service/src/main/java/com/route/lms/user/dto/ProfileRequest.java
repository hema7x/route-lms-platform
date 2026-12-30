package com.route.lms.user.dto;

import com.route.lms.common.validation.EgyptianMobile;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProfileRequest(
        @NotNull @Pattern(regexp = "\\s*\\S.{1,98}\\S\\s*", message = "must have 3 to 100 characters") String fullName,
        @NotBlank @Email @Size(max = 255) String email,
        @EgyptianMobile String phone,
        @Size(max = 300) String bio) {
}
