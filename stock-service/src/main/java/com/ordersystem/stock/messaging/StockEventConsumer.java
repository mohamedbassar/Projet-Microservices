package com.ordersystem.stock.messaging;

import com.ordersystem.stock.service.StockReservationService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class StockEventConsumer {
    private final StockReservationService reservationService;

    public StockEventConsumer(StockReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @RabbitListener(queues = RabbitMQConfig.ORDER_CREATED_QUEUE)
    public void onOrderCreated(OrderEvent event) {
        reservationService.reserveStock(event);
    }

    @RabbitListener(queues = RabbitMQConfig.PAYMENT_FAILED_QUEUE)
    public void onPaymentFailed(OrderEvent event) {
        reservationService.releaseStock(event);
    }
}
