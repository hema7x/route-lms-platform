package com.route.lms.support.dto;

import com.route.lms.file.dto.FileResponse;
import com.route.lms.support.entity.SupportType;
import com.route.lms.user.dto.PersonResponse;

import java.time.LocalDateTime;
import java.util.List;

public record SupportResponse(Long id, PersonResponse author, PersonResponse recipient, String courseTitle,
                              SupportType type, String subject, String content, FileResponse file, Status status,
                              boolean waitingForMe, LocalDateTime createdAt, List<Reply> replies) {

    public enum Status {
        WAITING, ANSWERED, SOLVED
    }

    public record Reply(Long id, PersonResponse author, String content, LocalDateTime createdAt) {
    }
}
