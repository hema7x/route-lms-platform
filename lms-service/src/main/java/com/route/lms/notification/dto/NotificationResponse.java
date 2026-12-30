package com.route.lms.notification.dto;

import com.route.lms.notification.entity.Notification;

import java.time.LocalDateTime;

public record NotificationResponse(Long id, String text, String link, boolean read, LocalDateTime createdAt) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getText(), notification.getLink(),
                notification.isSeen(), notification.getCreatedAt());
    }
}
