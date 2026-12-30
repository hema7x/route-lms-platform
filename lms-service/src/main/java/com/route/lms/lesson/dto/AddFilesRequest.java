package com.route.lms.lesson.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AddFilesRequest(@NotEmpty @Size(max = 20) List<@NotNull Long> fileIds) {
}
