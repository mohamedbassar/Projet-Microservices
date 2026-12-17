package com.ordersystem.order.messaging;

import com.ordersystem.order.entity.Order;
import com.ordersystem.order.entity.OrderItem;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

@Component
public class OrderEventPublisher {
    private final RabbitTemplate rabbitTemplate;

    public OrderEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishOrderCreated(Order order) {
        publishAfterCommit("order.created", toEvent(order));
    }

    public void publishOrderConfirmed(Order order) {
        publishAfterCommit("order.confirmed", toEvent(order));
    }

    public void publishOrderCancelled(Order order) {
        publishAfterCommit("order.cancelled", toEvent(order));
    }

    private OrderEvent toEvent(Order order) {
        List<OrderEvent.Item> items = order.getItems().stream()
                .map(item -> new OrderEvent.Item(item.getProductId(), item.getQuantity()))
                .toList();
        return new OrderEvent(order.getId(), order.getUserId(), items, null, order.getTotal());
    }

    private void publishAfterCommit(String routingKey, OrderEvent event) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Order events must be published within a transaction");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, routingKey, event);
            }
        });
    }
}
