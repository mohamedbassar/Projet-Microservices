package com.ordersystem.stock.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class StockEventPublisher {
    private final RabbitTemplate rabbitTemplate;

    public StockEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishStockReserved(StockReservedEvent event) {
        publishAfterCommit("stock.reserved", event);
    }

    public void publishStockRejected(StockRejectedEvent event) {
        publishAfterCommit("stock.rejected", event);
    }

    private void publishAfterCommit(String routingKey, Object event) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Stock events must be published within a transaction");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, routingKey, event);
            }
        });
    }
}
