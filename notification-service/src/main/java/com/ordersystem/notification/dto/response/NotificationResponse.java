package com.ordersystem.notification.dto.response;

import com.ordersystem.notification.entity.NotificationType;

import java.time.LocalDateTime;

public record NotificationResponse(
        Long id,
        Long userId,
        Long orderId,
        String message,
        NotificationType type,
        LocalDateTime createdAt,
        boolean read
) {
}
