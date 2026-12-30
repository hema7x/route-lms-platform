package com.route.lms.file.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
public class FileStorage {

    private static final Pattern KEY = Pattern.compile("[0-9a-f-]{36}");

    private final Path folder;

    public FileStorage(@Value("${app.files.path}") Path folder) {
        this.folder = folder.toAbsolutePath().normalize();
    }

    public String save(InputStream content) {
        String key = UUID.randomUUID().toString();
        try {
            Files.createDirectories(folder);
            Files.copy(content, folder.resolve(key));
            return key;
        } catch (IOException e) {
            delete(key);
            throw new UncheckedIOException(e);
        }
    }

    public Optional<Resource> open(String key) {
        if (!KEY.matcher(key).matches()) {
            return Optional.empty();
        }
        Path file = folder.resolve(key);
        return Files.isRegularFile(file) ? Optional.of(new FileSystemResource(file)) : Optional.empty();
    }

    public void delete(String key) {
        try {
            Files.deleteIfExists(folder.resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
