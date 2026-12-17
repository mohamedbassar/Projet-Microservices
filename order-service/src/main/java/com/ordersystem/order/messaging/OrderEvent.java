package com.ordersystem.order.messaging;

import java.math.BigDecimal;
import java.util.List;

public record OrderEvent(
        Long orderId,
        Long userId,
        List<Item> items,
        String email,
        BigDecimal total
) {
    public record Item(Long productId, Integer quantity) {
    }
}
