package com.route.lms.file.dto;

public record FileResponse(Long id, String name, String contentType, Long size, String url) {
}
