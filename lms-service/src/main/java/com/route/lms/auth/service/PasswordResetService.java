package com.route.lms.auth.service;

import com.route.lms.auth.event.PasswordResetRequested;
import com.route.lms.common.error.ApiException;
import com.route.lms.user.entity.PasswordReset;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.PasswordResetRepository;
import com.route.lms.user.repository.RefreshTokenRepository;
import com.route.lms.user.repository.UserRepository;
import com.route.lms.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final Duration LIFETIME = Duration.ofMinutes(30);

    private final UserRepository users;
    private final PasswordResetRepository resets;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;

    @Transactional
    public void request(String email) {
        users.findByEmail(UserService.normalizeEmail(email)).ifPresent(user -> {
            String token = TokenService.randomToken();
            resets.deleteAllOf(user.getId());
            resets.save(PasswordReset.builder().user(user).token(TokenService.hash(token))
                    .expiresAt(LocalDateTime.now().plus(LIFETIME)).build());
            events.publishEvent(new PasswordResetRequested(user.getFullName(), user.getEmail(), token));
        });
    }

    @Transactional
    public void reset(String token, String password) {
        User user = resets.findByToken(TokenService.hash(token))
                .filter(reset -> reset.getExpiresAt().isAfter(LocalDateTime.now()))
                .map(PasswordReset::getUser)
                .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_RESET_LINK",
                        "This link has expired. Ask for a new one"));
        user.setPassword(passwordEncoder.encode(password));
        users.flush();
        resets.deleteAllOf(user.getId());
        refreshTokens.revokeAllOf(user.getId());
    }
}
