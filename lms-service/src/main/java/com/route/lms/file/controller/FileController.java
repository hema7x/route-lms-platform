package com.route.lms.file.controller;

import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.file.dto.FileResponse;
import com.route.lms.file.service.FileService;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class FileController {

    private static final Set<String> SHOWN_IN_BROWSER = Set.of("application/pdf", "image/png", "image/jpeg",
            "image/gif", "image/webp", "image/avif", "video/mp4", "video/webm", "video/ogg", "video/quicktime");

    private final FileService fileService;

    @PostMapping(path = "/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('STUDENT', 'INSTRUCTOR', 'ADMIN')")
    public FileResponse upload(@RequestParam MultipartFile file, @AuthenticationPrincipal AuthenticatedUser user) {
        return fileService.upload(file, user);
    }

    @GetMapping("/files/{id}")
    @SecurityRequirements
    public ResponseEntity<Resource> download(@PathVariable Long id, @RequestParam long expires,
                                             @RequestParam String signature,
                                             @RequestParam(defaultValue = "false") boolean download) {
        FileService.Download opened = fileService.open(id, expires, signature);
        String type = opened.file().getContentType().toLowerCase(Locale.ROOT);
        boolean inline = !download && SHOWN_IN_BROWSER.contains(type);
        ContentDisposition disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(opened.file().getName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .contentType(inline ? MediaType.parseMediaType(type) : MediaType.APPLICATION_OCTET_STREAM)
                .body(opened.content());
    }

    @GetMapping("/photos/{key}")
    @SecurityRequirements
    public ResponseEntity<Resource> photo(@PathVariable String key) {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .contentType(MediaType.IMAGE_JPEG).body(fileService.openPhoto(key));
    }
}
