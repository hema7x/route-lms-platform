package com.route.lms.user.service;

import com.route.lms.common.error.ApiException;
import com.route.lms.common.validation.EgyptianMobile;
import com.route.lms.file.service.FileStorage;
import com.route.lms.user.dto.ChangePasswordRequest;
import com.route.lms.user.dto.EmailPreferences;
import com.route.lms.user.dto.ProfileRequest;
import com.route.lms.user.dto.UserResponse;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.RefreshTokenRepository;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private static final int PHOTO_SIDE = 256;
    private static final int LARGEST_SIDE = 6000;

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final FileStorage storage;

    @Transactional
    public UserResponse update(Long userId, ProfileRequest request) {
        User user = users.findById(userId).orElseThrow();
        String email = UserService.normalizeEmail(request.email());
        if (!email.equals(user.getEmail()) && users.existsByEmail(email)) {
            throw UserService.emailTaken();
        }
        user.setFullName(request.fullName().strip());
        user.setEmail(email);
        user.setPhone(EgyptianMobile.Validator.normalize(request.phone()));
        user.setBio(StringUtils.hasText(request.bio()) ? request.bio().strip() : null);
        try {
            return UserResponse.from(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException e) {
            throw UserService.emailTaken();
        }
    }

    @Transactional
    public UserResponse setPhoto(Long userId, MultipartFile photo) {
        User user = users.findById(userId).orElseThrow();
        String old = user.getPhotoKey();
        user.setPhotoKey(storage.save(new ByteArrayInputStream(square(photo))));
        users.flush();
        if (old != null) {
            storage.delete(old);
        }
        return UserResponse.from(user);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = users.findById(userId).orElseThrow();
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "WRONG_PASSWORD",
                    "The current password is not correct");
        }
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        refreshTokens.revokeAllOf(userId);
    }

    @Transactional
    public UserResponse setEmails(Long userId, EmailPreferences request) {
        User user = users.findById(userId).orElseThrow();
        user.setEmailGrades(request.grades());
        user.setEmailNews(request.news());
        user.setEmailPosts(request.posts());
        user.setEmailDue(request.due());
        return UserResponse.from(user);
    }

    private static byte[] square(MultipartFile photo) {
        try (var input = ImageIO.createImageInputStream(photo.getInputStream())) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw invalidPhoto();
            }
            var reader = readers.next();
            try {
                reader.setInput(input);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width > LARGEST_SIDE || height > LARGEST_SIDE) {
                    throw invalidPhoto();
                }
                BufferedImage source = reader.read(0);
                int side = Math.min(width, height);
                BufferedImage result = new BufferedImage(PHOTO_SIDE, PHOTO_SIDE, BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = result.createGraphics();
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                graphics.drawImage(source, 0, 0, PHOTO_SIDE, PHOTO_SIDE, (width - side) / 2, (height - side) / 2,
                        (width + side) / 2, (height + side) / 2, Color.WHITE, null);
                graphics.dispose();
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                ImageIO.write(result, "jpg", output);
                return output.toByteArray();
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw invalidPhoto();
        }
    }

    private static ApiException invalidPhoto() {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_PHOTO", "Choose a JPG or PNG image");
    }
}
