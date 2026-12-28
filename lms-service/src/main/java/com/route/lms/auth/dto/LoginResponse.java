package com.route.lms.auth.dto;

/** {@code expiresIn} is the lifetime of the access token in seconds. */
public record LoginResponse(String accessToken, String refreshToken, long expiresIn) {

    @Override
    public String toString() {
        return "LoginResponse[]";
    }
}
