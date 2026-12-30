package com.route.lms.file.service;

import com.route.lms.common.config.JwtProperties;
import com.route.lms.file.dto.FileResponse;
import com.route.lms.file.entity.StoredFile;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

@Component
public class FileLinks {

    private static final long STEP = Duration.ofHours(6).toSeconds();

    private final Clock clock;
    private final SecretKeySpec key;

    public FileLinks(Clock clock, JwtProperties properties) {
        this.clock = clock;
        this.key = new SecretKeySpec(properties.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public FileResponse link(StoredFile file) {
        if (file == null) {
            return null;
        }
        long expires = (clock.instant().getEpochSecond() / STEP + 2) * STEP;
        return new FileResponse(file.getId(), file.getName(), file.getContentType(), file.getSizeBytes(),
                "/api/v1/files/" + file.getId() + "?expires=" + expires + "&signature=" + sign(file.getId(), expires));
    }

    boolean isValid(Long id, long expires, String signature) {
        return expires > clock.instant().getEpochSecond() && MessageDigest.isEqual(
                sign(id, expires).getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8));
    }

    private String sign(Long id, long expires) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return HexFormat.of().formatHex(
                    mac.doFinal(("file:" + id + ":" + expires).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
