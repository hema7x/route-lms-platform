package com.route.lms.common.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties("app.jwt")
public record JwtProperties(
        @NotNull @Size(min = 32, message = "must have at least 32 characters") String secret,
        @NotNull Duration accessTokenTtl,
        @NotNull Duration refreshTokenTtl) {

    /** Records print every field by default; the secret must never reach a log. */
    @Override
    public String toString() {
        return "JwtProperties[accessTokenTtl=" + accessTokenTtl + ", refreshTokenTtl=" + refreshTokenTtl + "]";
    }
}
