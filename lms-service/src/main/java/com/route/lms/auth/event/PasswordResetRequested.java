package com.route.lms.auth.event;

public record PasswordResetRequested(String name, String email, String token) {

    @Override
    public String toString() {
        return "PasswordResetRequested[]";
    }
}
