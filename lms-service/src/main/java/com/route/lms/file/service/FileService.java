package com.route.lms.file.service;

import com.route.lms.common.error.ApiException;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.file.dto.FileResponse;
import com.route.lms.file.entity.StoredFile;
import com.route.lms.file.repository.StoredFileRepository;
import com.route.lms.user.entity.Role;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

@Service
@RequiredArgsConstructor
public class FileService {

    private static final long MB = 1024L * 1024;
    private static final long FILE_LIMIT = 20 * MB;
    private static final long VIDEO_LIMIT = 500 * MB;

    private final StoredFileRepository files;
    private final UserRepository users;
    private final FileStorage storage;
    private final FileLinks links;

    public record Download(StoredFile file, Resource content) {
    }

    @Transactional
    public FileResponse upload(MultipartFile upload, AuthenticatedUser user) {
        String type = upload.getContentType() == null ? "application/octet-stream" : upload.getContentType();
        long limit = isVideo(type) && user.role() != Role.STUDENT ? VIDEO_LIMIT : FILE_LIMIT;
        if (upload.isEmpty()) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "FILE_EMPTY", "The file is empty");
        }
        if (upload.getSize() > limit) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "FILE_TOO_LARGE",
                    "The file must be under " + limit / MB + " MB");
        }
        try (InputStream content = upload.getInputStream()) {
            StoredFile file = files.save(StoredFile.builder()
                    .owner(users.getReferenceById(user.id()))
                    .name(cleanName(upload.getOriginalFilename()))
                    .contentType(type.length() > 150 ? "application/octet-stream" : type)
                    .sizeBytes(upload.getSize())
                    .storageKey(storage.save(content))
                    .build());
            return links.link(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Transactional(readOnly = true)
    public StoredFile claim(Long id, Long ownerId) {
        if (id == null) {
            return null;
        }
        return files.findByIdAndOwnerId(id, ownerId).orElseThrow(FileService::notFound);
    }

    @Transactional(readOnly = true)
    public Download open(Long id, long expires, String signature) {
        if (!links.isValid(id, expires, signature)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "LINK_EXPIRED", "This link has expired. Reload the page");
        }
        StoredFile file = files.findById(id).orElseThrow(FileService::notFound);
        return new Download(file, storage.open(file.getStorageKey()).orElseThrow(FileService::notFound));
    }

    public Resource openPhoto(String key) {
        return storage.open(key).orElseThrow(FileService::notFound);
    }

    public static boolean isVideo(String contentType) {
        return contentType.startsWith("video/");
    }

    private static String cleanName(String name) {
        String clean = name == null ? "" : name.replaceAll("^.*[/\\\\]", "").replaceAll("\\p{Cntrl}", "").strip();
        if (clean.isEmpty()) {
            return "file";
        }
        return clean.length() > 255 ? clean.substring(clean.length() - 255) : clean;
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "FILE_NOT_FOUND", "File not found");
    }
}
