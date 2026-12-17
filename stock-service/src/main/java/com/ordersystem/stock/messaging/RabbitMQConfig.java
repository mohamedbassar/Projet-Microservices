package com.ordersystem.stock.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {
    public static final String EXCHANGE = "orders.exchange";
    public static final String ORDER_CREATED_QUEUE = "stock.order-created";
    public static final String PAYMENT_FAILED_QUEUE = "stock.payment-failed";

    @Bean
    public TopicExchange ordersExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter(
                "com.ordersystem.order.messaging",
                "com.ordersystem.stock.messaging"
        );
    }

    @Bean
    public Queue orderCreatedQueue() {
        return new Queue(ORDER_CREATED_QUEUE, true);
    }

    @Bean
    public Queue paymentFailedQueue() {
        return new Queue(PAYMENT_FAILED_QUEUE, true);
    }

    @Bean
    public Binding orderCreatedBinding(
            @Qualifier("orderCreatedQueue") Queue orderCreatedQueue,
            TopicExchange ordersExchange
    ) {
        return BindingBuilder.bind(orderCreatedQueue).to(ordersExchange).with("order.created");
    }

    @Bean
    public Binding paymentFailedBinding(
            @Qualifier("paymentFailedQueue") Queue paymentFailedQueue,
            TopicExchange ordersExchange
    ) {
        return BindingBuilder.bind(paymentFailedQueue).to(ordersExchange).with("payment.failed");
    }
}
