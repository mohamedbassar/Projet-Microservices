package com.ordersystem.stock.service;

import com.ordersystem.stock.messaging.OrderEvent;

public interface StockReservationService {
    void reserveStock(OrderEvent event);

    void releaseStock(OrderEvent event);
}
