package com.ordersystem.payment.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class PaymentEventPublisher {
    private final RabbitTemplate rabbitTemplate;

    public PaymentEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishPaymentSucceeded(PaymentResultEvent event) {
        publishAfterCommit("payment.succeeded", event);
    }

    public void publishPaymentFailed(PaymentResultEvent event) {
        publishAfterCommit("payment.failed", event);
    }

    private void publishAfterCommit(String routingKey, PaymentResultEvent event) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Payment events must be published within a transaction");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, routingKey, event);
            }
        });
    }
}
