package com.ordersystem.payment.service;

import com.ordersystem.payment.messaging.StockReservedEvent;

public interface PaymentService {
    void processPayment(StockReservedEvent event);
}
