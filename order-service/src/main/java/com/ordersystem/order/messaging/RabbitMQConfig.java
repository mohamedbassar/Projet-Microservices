package com.ordersystem.order.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {
    public static final String EXCHANGE = "orders.exchange";
    public static final String STOCK_REJECTED_QUEUE = "order.stock-rejected";
    public static final String PAYMENT_SUCCEEDED_QUEUE = "order.payment-succeeded";
    public static final String PAYMENT_FAILED_QUEUE = "order.payment-failed";

    @Bean
    public TopicExchange ordersExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter("com.ordersystem.order.messaging");
    }

    @Bean
    public Queue stockRejectedQueue() {
        return new Queue(STOCK_REJECTED_QUEUE, true);
    }

    @Bean
    public Queue paymentSucceededQueue() {
        return new Queue(PAYMENT_SUCCEEDED_QUEUE, true);
    }

    @Bean
    public Queue paymentFailedQueue() {
        return new Queue(PAYMENT_FAILED_QUEUE, true);
    }

    @Bean
    public Binding stockRejectedBinding(Queue stockRejectedQueue, TopicExchange ordersExchange) {
        return BindingBuilder.bind(stockRejectedQueue).to(ordersExchange).with("stock.rejected");
    }

    @Bean
    public Binding paymentSucceededBinding(Queue paymentSucceededQueue, TopicExchange ordersExchange) {
        return BindingBuilder.bind(paymentSucceededQueue).to(ordersExchange).with("payment.succeeded");
    }

    @Bean
    public Binding paymentFailedBinding(Queue paymentFailedQueue, TopicExchange ordersExchange) {
        return BindingBuilder.bind(paymentFailedQueue).to(ordersExchange).with("payment.failed");
    }
}
