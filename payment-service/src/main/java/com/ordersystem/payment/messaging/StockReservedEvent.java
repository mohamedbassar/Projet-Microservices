package com.ordersystem.payment.messaging;

import java.math.BigDecimal;
import java.util.List;

public record StockReservedEvent(
        Long orderId,
        Long userId,
        List<Item> items,
        String email,
        BigDecimal total
) {
    public record Item(Long productId, Integer quantity, BigDecimal unitPrice) {
    }
}
