package com.ordersystem.notification.messaging;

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
    public static final String ORDER_STATUS_QUEUE = "notification.order-status";

    @Bean
    public TopicExchange ordersExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter(
                "com.ordersystem.order.messaging",
                "com.ordersystem.notification.messaging"
        );
    }

    @Bean
    public Queue orderStatusQueue() {
        return new Queue(ORDER_STATUS_QUEUE, true);
    }

    @Bean
    public Binding orderConfirmedBinding(
            @Qualifier("orderStatusQueue") Queue orderStatusQueue,
            TopicExchange ordersExchange
    ) {
        return BindingBuilder.bind(orderStatusQueue).to(ordersExchange).with("order.confirmed");
    }

    @Bean
    public Binding orderCancelledBinding(
            @Qualifier("orderStatusQueue") Queue orderStatusQueue,
            TopicExchange ordersExchange
    ) {
        return BindingBuilder.bind(orderStatusQueue).to(ordersExchange).with("order.cancelled");
    }
}
