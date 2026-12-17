package com.ordersystem.notification.messaging;

import java.math.BigDecimal;
import java.util.List;

public record OrderStatusEvent(
        Long orderId,
        Long userId,
        List<Item> items,
        String email,
        BigDecimal total
) {
    public record Item(Long productId, Integer quantity) {
    }
}
