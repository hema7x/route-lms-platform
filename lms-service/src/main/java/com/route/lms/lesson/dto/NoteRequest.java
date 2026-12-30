package com.route.lms.lesson.dto;

import jakarta.validation.constraints.Size;

public record NoteRequest(@Size(max = 20000) String content) {
}
