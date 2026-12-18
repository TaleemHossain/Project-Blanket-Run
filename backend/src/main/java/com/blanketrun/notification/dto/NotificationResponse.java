package com.blanketrun.notification.dto;

import com.blanketrun.notification.Notification;

public record NotificationResponse(
        String id,
        String type,
        String title,
        String message,
        String referenceId,
        boolean read,
        String createdAt
) {
    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(
                n.getNotificationId(),
                n.getType(),
                n.getTitle(),
                n.getMessage(),
                n.getReferenceId(),
                Boolean.TRUE.equals(n.getRead()),
                n.getCreatedAt()
        );
    }
}
