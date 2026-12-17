package com.ordersystem.order.messaging;

import com.ordersystem.order.entity.OrderStatus;
import com.ordersystem.order.service.OrderService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class OrderEventConsumer {
    private final OrderService orderService;

    public OrderEventConsumer(OrderService orderService) {
        this.orderService = orderService;
    }

    @RabbitListener(queues = RabbitMQConfig.STOCK_REJECTED_QUEUE)
    public void onStockRejected(OrderEvent event) {
        orderService.updateStatus(event.orderId(), OrderStatus.CANCELLED);
    }

    @RabbitListener(queues = RabbitMQConfig.PAYMENT_SUCCEEDED_QUEUE)
    public void onPaymentSucceeded(OrderEvent event) {
        orderService.updateStatus(event.orderId(), OrderStatus.CONFIRMED);
    }

    @RabbitListener(queues = RabbitMQConfig.PAYMENT_FAILED_QUEUE)
    public void onPaymentFailed(OrderEvent event) {
        orderService.updateStatus(event.orderId(), OrderStatus.CANCELLED);
    }
}
