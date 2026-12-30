package com.route.lms.chat.dto;

import com.route.lms.file.dto.FileResponse;
import com.route.lms.user.dto.PersonResponse;

import java.time.LocalDateTime;
import java.util.List;

public record ChatResponse(Long lastReadId, List<Message> messages) {

    public record Message(Long id, PersonResponse author, String content, FileResponse file, Quote replyTo,
                          List<Reaction> reactions, LocalDateTime createdAt) {
    }

    public record Quote(Long id, Long authorId, String authorName, String text) {
    }

    public record Reaction(int emoji, boolean mine, List<String> names) {
    }
}
