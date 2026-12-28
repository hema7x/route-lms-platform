package com.route.lms.auth.dto;

public record LoginResponse(String accessToken, String refreshToken, long expiresIn) {

    @Override
    public String toString() {
        return "LoginResponse[]";
    }
}
