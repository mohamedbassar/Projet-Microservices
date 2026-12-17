package com.ordersystem.stock.messaging;

public record StockRejectedEvent(Long orderId, Long userId, String reason) {
}
