package com.ordersystem.notification.service.impl;

import com.ordersystem.notification.entity.Notification;
import com.ordersystem.notification.entity.NotificationType;
import com.ordersystem.notification.mapper.NotificationMapper;
import com.ordersystem.notification.messaging.OrderStatusEvent;
import com.ordersystem.notification.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTests {
    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationMapper notificationMapper;

    @InjectMocks
    private NotificationServiceImpl notificationService;

    @Test
    void confirmedEventCreatesOneUnreadNotificationForItsUser() {
        OrderStatusEvent event = new OrderStatusEvent(72L, 9L, List.of(), null, null);
        when(notificationRepository.existsByOrderIdAndType(72L, NotificationType.ORDER_CONFIRMED))
                .thenReturn(false);

        notificationService.handleOrderStatusEvent(event, "order.confirmed");

        ArgumentCaptor<Notification> notificationCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(notificationCaptor.capture());
        Notification notification = notificationCaptor.getValue();
        assertEquals(9L, notification.getUserId());
        assertEquals(72L, notification.getOrderId());
        assertEquals(NotificationType.ORDER_CONFIRMED, notification.getType());
        assertEquals("Your order 72 has been confirmed.", notification.getMessage());
        assertFalse(notification.isRead());
    }

    @Test
    void cancelledEventCreatesCancellationNotification() {
        OrderStatusEvent event = new OrderStatusEvent(73L, 9L, List.of(), null, null);
        when(notificationRepository.existsByOrderIdAndType(73L, NotificationType.ORDER_CANCELLED))
                .thenReturn(false);

        notificationService.handleOrderStatusEvent(event, "order.cancelled");

        ArgumentCaptor<Notification> notificationCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(notificationCaptor.capture());
        assertEquals(NotificationType.ORDER_CANCELLED, notificationCaptor.getValue().getType());
        assertEquals("Your order 73 has been cancelled.", notificationCaptor.getValue().getMessage());
    }

    @Test
    void duplicateOrderStatusEventDoesNotCreateAnotherNotification() {
        OrderStatusEvent event = new OrderStatusEvent(74L, 9L, List.of(), null, null);
        when(notificationRepository.existsByOrderIdAndType(74L, NotificationType.ORDER_CONFIRMED))
                .thenReturn(true);

        notificationService.handleOrderStatusEvent(event, "order.confirmed");

        verify(notificationRepository, never()).save(any(Notification.class));
    }
}
