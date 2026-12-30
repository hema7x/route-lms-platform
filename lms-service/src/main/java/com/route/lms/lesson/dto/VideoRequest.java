package com.route.lms.lesson.dto;

import jakarta.validation.constraints.Size;

public record VideoRequest(Long fileId, @Size(max = 300) String link) {
}
