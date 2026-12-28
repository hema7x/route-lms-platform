package com.route.lms.auth.dto;

/** {@code expiresIn} is the lifetime of the access token in seconds. */
public record AccessTokenResponse(String accessToken, long expiresIn) {

    @Override
    public String toString() {
        return "AccessTokenResponse[]";
    }
}
