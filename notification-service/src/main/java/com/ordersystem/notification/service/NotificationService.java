package com.ordersystem.notification.service;

import com.ordersystem.notification.dto.response.NotificationResponse;
import com.ordersystem.notification.messaging.OrderStatusEvent;

import java.util.List;

public interface NotificationService {
    List<NotificationResponse> getNotificationsForUser(Long userId);

    void handleOrderStatusEvent(OrderStatusEvent event, String routingKey);
}
