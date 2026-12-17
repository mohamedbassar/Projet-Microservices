package com.ordersystem.payment.service.impl;

import com.ordersystem.payment.entity.Payment;
import com.ordersystem.payment.messaging.PaymentEventPublisher;
import com.ordersystem.payment.messaging.PaymentResultEvent;
import com.ordersystem.payment.messaging.StockReservedEvent;
import com.ordersystem.payment.repository.PaymentRepository;
import com.ordersystem.payment.service.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class PaymentServiceImpl implements PaymentService {
    private static final Logger logger = LoggerFactory.getLogger(PaymentServiceImpl.class);
    private static final BigDecimal PAYMENT_LIMIT = new BigDecimal("10000.00");

    private final PaymentRepository paymentRepository;
    private final PaymentEventPublisher eventPublisher;

    public PaymentServiceImpl(PaymentRepository paymentRepository, PaymentEventPublisher eventPublisher) {
        this.paymentRepository = paymentRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public void processPayment(StockReservedEvent event) {
        validateEvent(event);
        if (paymentRepository.findByOrderId(event.orderId()).isPresent()) {
            logger.info("Ignoring duplicate stock.reserved event for order {}", event.orderId());
            return;
        }

        Payment payment = new Payment(event.orderId(), event.total());
        if (event.total().compareTo(PAYMENT_LIMIT) <= 0) {
            payment.markSucceeded();
            paymentRepository.save(payment);
            eventPublisher.publishPaymentSucceeded(new PaymentResultEvent(event.orderId()));
        } else {
            payment.markFailed();
            paymentRepository.save(payment);
            eventPublisher.publishPaymentFailed(new PaymentResultEvent(event.orderId()));
        }
    }

    private void validateEvent(StockReservedEvent event) {
        if (event == null || event.orderId() == null || event.orderId() <= 0
                || event.total() == null || event.total().signum() < 0) {
            throw new IllegalArgumentException("stock.reserved event must contain a valid orderId and total");
        }
    }
}
