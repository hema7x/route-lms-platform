package com.route.lms.assignment.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;

public record SubmitRequest(String content, Long fileId) {

    @JsonIgnore
    @AssertTrue(message = "write an answer or attach a file")
    public boolean isNotEmpty() {
        return fileId != null || content != null && !content.isBlank();
    }

    public String text() {
        return content == null || content.isBlank() ? "See the attached file." : content;
    }
}
