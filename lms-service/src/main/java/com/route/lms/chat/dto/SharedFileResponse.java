package com.route.lms.chat.dto;

import com.route.lms.file.dto.FileResponse;

import java.time.LocalDateTime;

public record SharedFileResponse(FileResponse file, String authorName, LocalDateTime createdAt) {
}
