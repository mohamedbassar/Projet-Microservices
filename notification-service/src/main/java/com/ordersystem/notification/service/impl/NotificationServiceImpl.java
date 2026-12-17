package com.ordersystem.notification.service.impl;

import com.ordersystem.notification.dto.response.NotificationResponse;
import com.ordersystem.notification.entity.Notification;
import com.ordersystem.notification.entity.NotificationType;
import com.ordersystem.notification.mapper.NotificationMapper;
import com.ordersystem.notification.messaging.OrderStatusEvent;
import com.ordersystem.notification.repository.NotificationRepository;
import com.ordersystem.notification.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationServiceImpl implements NotificationService {
    private static final Logger logger = LoggerFactory.getLogger(NotificationServiceImpl.class);

    private final NotificationRepository notificationRepository;
    private final NotificationMapper notificationMapper;

    public NotificationServiceImpl(
            NotificationRepository notificationRepository,
            NotificationMapper notificationMapper
    ) {
        this.notificationRepository = notificationRepository;
        this.notificationMapper = notificationMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationResponse> getNotificationsForUser(Long userId) {
        return notificationRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(notificationMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public void handleOrderStatusEvent(OrderStatusEvent event, String routingKey) {
        validateEvent(event);
        NotificationType type = notificationTypeFor(routingKey);
        if (notificationRepository.existsByOrderIdAndType(event.orderId(), type)) {
            logger.info("Ignoring duplicate {} event for order {}", routingKey, event.orderId());
            return;
        }

        Notification notification = new Notification(
                event.userId(),
                event.orderId(),
                messageFor(event.orderId(), type),
                type
        );
        notificationRepository.save(notification);
        logEmailSimulation(event, type);
    }

    private void validateEvent(OrderStatusEvent event) {
        if (event == null || event.orderId() == null || event.orderId() <= 0
                || event.userId() == null || event.userId() <= 0) {
            throw new IllegalArgumentException("Order status event must contain positive orderId and userId values");
        }
    }

    private NotificationType notificationTypeFor(String routingKey) {
        return switch (routingKey) {
            case "order.confirmed" -> NotificationType.ORDER_CONFIRMED;
            case "order.cancelled" -> NotificationType.ORDER_CANCELLED;
            default -> throw new IllegalArgumentException("Unsupported order status routing key: " + routingKey);
        };
    }

    private String messageFor(Long orderId, NotificationType type) {
        return switch (type) {
            case ORDER_CONFIRMED -> "Your order " + orderId + " has been confirmed.";
            case ORDER_CANCELLED -> "Your order " + orderId + " has been cancelled.";
        };
    }

    private void logEmailSimulation(OrderStatusEvent event, NotificationType type) {
        if (event.email() == null || event.email().isBlank()) {
            logger.warn(
                    "Simulated email notification for order {} and user {} (recipient unavailable)",
                    event.orderId(),
                    event.userId()
            );
            return;
        }
        logger.info(
                "Simulated email sent for order {} with notification type {} (recipient provided)",
                event.orderId(),
                type
        );
    }
}
