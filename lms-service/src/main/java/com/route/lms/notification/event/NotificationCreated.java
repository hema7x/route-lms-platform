package com.route.lms.notification.event;

public record NotificationCreated(String name, String email, String text, String link) {
}
