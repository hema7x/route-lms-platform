package com.route.lms.lesson.dto;

import com.route.lms.user.dto.PersonResponse;

import java.time.LocalDateTime;
import java.util.List;

public record PostResponse(Long id, PersonResponse author, boolean instructor, String content, LocalDateTime createdAt,
                           List<PostResponse> replies) {
}
