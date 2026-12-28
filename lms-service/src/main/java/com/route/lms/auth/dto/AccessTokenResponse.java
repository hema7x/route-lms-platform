package com.route.lms.auth.dto;

public record AccessTokenResponse(String accessToken, long expiresIn) {

    @Override
    public String toString() {
        return "AccessTokenResponse[]";
    }
}
