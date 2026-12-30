package com.route.lms.auth.service;

import com.route.lms.common.config.JwtProperties;
import com.route.lms.common.error.ApiException;
import com.route.lms.user.entity.AccountStatus;
import com.route.lms.user.entity.RefreshToken;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class TokenService {

    private final JwtEncoder jwtEncoder;
    private final JwtProperties properties;
    private final RefreshTokenRepository refreshTokens;
    private static final SecureRandom RANDOM = new SecureRandom();

    public String issueAccessToken(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.getId().toString())
                .claim("role", user.getRole().name())
                .claim("pending", user.getStatus() == AccountStatus.PENDING)
                .issuedAt(now)
                .expiresAt(now.plus(properties.accessTokenTtl()))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public long accessTokenSeconds() {
        return properties.accessTokenTtl().toSeconds();
    }

    public String issueRefreshToken(User user) {
        String token = randomToken();
        refreshTokens.save(RefreshToken.builder()
                .token(hash(token))
                .user(user)
                .expiresAt(LocalDateTime.now().plus(properties.refreshTokenTtl()))
                .build());
        return token;
    }

    public User userOfRefreshToken(String token) {
        return refreshTokens.findByToken(hash(token))
                .filter(saved -> !saved.isRevoked() && saved.getExpiresAt().isAfter(LocalDateTime.now()))
                .map(RefreshToken::getUser)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN",
                        "The refresh token is not valid"));
    }

    public void revokeRefreshTokens(Long userId) {
        refreshTokens.revokeAllOf(userId);
    }

    static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
