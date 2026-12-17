package com.ordersystem.payment.service.impl;

import com.ordersystem.payment.entity.Payment;
import com.ordersystem.payment.entity.PaymentStatus;
import com.ordersystem.payment.messaging.PaymentEventPublisher;
import com.ordersystem.payment.messaging.PaymentResultEvent;
import com.ordersystem.payment.messaging.StockReservedEvent;
import com.ordersystem.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTests {
    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentEventPublisher eventPublisher;

    @InjectMocks
    private PaymentServiceImpl paymentService;

    @Test
    void paymentAtTheLimitSucceeds() {
        StockReservedEvent event = reservedEvent(51L, "10000.00");
        when(paymentRepository.findByOrderId(51L)).thenReturn(Optional.empty());

        paymentService.processPayment(event);

        ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(paymentCaptor.capture());
        assertEquals(PaymentStatus.SUCCEEDED, paymentCaptor.getValue().getStatus());
        assertEquals(new BigDecimal("10000.00"), paymentCaptor.getValue().getAmount());
        verify(eventPublisher).publishPaymentSucceeded(new PaymentResultEvent(51L));
        verify(eventPublisher, never()).publishPaymentFailed(any(PaymentResultEvent.class));
    }

    @Test
    void paymentAboveTheLimitFails() {
        StockReservedEvent event = reservedEvent(52L, "10000.01");
        when(paymentRepository.findByOrderId(52L)).thenReturn(Optional.empty());

        paymentService.processPayment(event);

        ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(paymentCaptor.capture());
        assertEquals(PaymentStatus.FAILED, paymentCaptor.getValue().getStatus());
        verify(eventPublisher).publishPaymentFailed(new PaymentResultEvent(52L));
        verify(eventPublisher, never()).publishPaymentSucceeded(any(PaymentResultEvent.class));
    }

    @Test
    void duplicateStockReservedEventDoesNotCreateAnotherPayment() {
        when(paymentRepository.findByOrderId(53L)).thenReturn(Optional.of(new Payment(53L, new BigDecimal("20.00"))));

        paymentService.processPayment(reservedEvent(53L, "20.00"));

        verify(paymentRepository, never()).save(any(Payment.class));
        verify(eventPublisher, never()).publishPaymentSucceeded(any(PaymentResultEvent.class));
        verify(eventPublisher, never()).publishPaymentFailed(any(PaymentResultEvent.class));
    }

    private StockReservedEvent reservedEvent(Long orderId, String total) {
        return new StockReservedEvent(orderId, 8L, null, null, new BigDecimal(total));
    }
}
