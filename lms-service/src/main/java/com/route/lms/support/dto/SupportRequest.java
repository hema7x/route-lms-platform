package com.route.lms.support.dto;

import com.route.lms.support.entity.SupportType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SupportRequest(Long cohortId, @NotNull SupportType type, @NotBlank @Size(max = 120) String subject,
                             @NotNull @Size(min = 10, max = 2000) String content, Long fileId) {

    public SupportRequest {
        content = content == null ? null : content.strip();
    }
}
