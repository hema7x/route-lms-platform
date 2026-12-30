package com.route.lms.chat.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

public record SendMessageRequest(@Size(max = 2000) String content, Long fileId, Long replyToId) {

    @JsonIgnore
    @AssertTrue(message = "write a message or attach a file")
    public boolean isNotEmpty() {
        return fileId != null || content != null && !content.isBlank();
    }
}
