package com.ordersystem.stock.service.impl;

import com.ordersystem.stock.entity.Product;
import com.ordersystem.stock.entity.ReservationStatus;
import com.ordersystem.stock.entity.StockOrderRejection;
import com.ordersystem.stock.entity.StockReservation;
import com.ordersystem.stock.entity.StockReservationItem;
import com.ordersystem.stock.messaging.OrderEvent;
import com.ordersystem.stock.messaging.StockEventPublisher;
import com.ordersystem.stock.messaging.StockRejectedEvent;
import com.ordersystem.stock.messaging.StockReservedEvent;
import com.ordersystem.stock.repository.ProductRepository;
import com.ordersystem.stock.repository.StockOrderRejectionRepository;
import com.ordersystem.stock.repository.StockReservationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StockReservationServiceImplTests {
    @Mock
    private ProductRepository productRepository;

    @Mock
    private StockReservationRepository reservationRepository;

    @Mock
    private StockOrderRejectionRepository rejectionRepository;

    @Mock
    private StockEventPublisher eventPublisher;

    @InjectMocks
    private StockReservationServiceImpl reservationService;

    @Test
    void reserveStockUsesDatabasePricesAndPublishesCalculatedTotal() {
        Product product = new Product("Keyboard", null, new BigDecimal("125.50"), 8);
        ReflectionTestUtils.setField(product, "id", 3L);
        OrderEvent event = new OrderEvent(
                41L,
                7L,
                List.of(new OrderEvent.Item(3L, 2)),
                "buyer@example.com",
                null
        );
        when(reservationRepository.findByOrderId(41L)).thenReturn(Optional.empty());
        when(productRepository.findAllByIdInForUpdate(anyCollection())).thenReturn(List.of(product));

        reservationService.reserveStock(event);

        assertEquals(6, product.getQuantity());
        ArgumentCaptor<StockReservation> reservationCaptor = ArgumentCaptor.forClass(StockReservation.class);
        verify(reservationRepository).save(reservationCaptor.capture());
        assertEquals(new BigDecimal("251.00"), reservationCaptor.getValue().getTotal());
        assertEquals(1, reservationCaptor.getValue().getItems().size());
        assertEquals(new BigDecimal("125.50"), reservationCaptor.getValue().getItems().get(0).getUnitPrice());

        ArgumentCaptor<StockReservedEvent> eventCaptor = ArgumentCaptor.forClass(StockReservedEvent.class);
        verify(eventPublisher).publishStockReserved(eventCaptor.capture());
        assertEquals(new BigDecimal("251.00"), eventCaptor.getValue().total());
        assertEquals(new BigDecimal("125.50"), eventCaptor.getValue().items().get(0).unitPrice());
        verify(eventPublisher, never()).publishStockRejected(any(StockRejectedEvent.class));
    }

    @Test
    void reserveStockRejectsInsufficientQuantityWithoutChangingInventory() {
        Product product = new Product("Keyboard", null, new BigDecimal("125.50"), 1);
        ReflectionTestUtils.setField(product, "id", 3L);
        OrderEvent event = new OrderEvent(42L, 7L, List.of(new OrderEvent.Item(3L, 2)), null, null);
        when(reservationRepository.findByOrderId(42L)).thenReturn(Optional.empty());
        when(productRepository.findAllByIdInForUpdate(anyCollection())).thenReturn(List.of(product));

        reservationService.reserveStock(event);

        assertEquals(1, product.getQuantity());
        verify(reservationRepository, never()).save(any(StockReservation.class));
        verify(rejectionRepository).save(any(StockOrderRejection.class));
        verify(eventPublisher).publishStockRejected(any(StockRejectedEvent.class));
        verify(eventPublisher, never()).publishStockReserved(any(StockReservedEvent.class));
    }

    @Test
    void reserveStockDoesNotRepublishAPreviouslyRejectedOrder() {
        OrderEvent event = new OrderEvent(45L, 7L, List.of(new OrderEvent.Item(3L, 2)), null, null);
        when(reservationRepository.findByOrderId(45L)).thenReturn(Optional.empty());
        when(rejectionRepository.existsByOrderId(45L)).thenReturn(true);

        reservationService.reserveStock(event);

        verify(productRepository, never()).findAllByIdInForUpdate(anyCollection());
        verify(rejectionRepository, never()).save(any(StockOrderRejection.class));
        verify(eventPublisher, never()).publishStockRejected(any(StockRejectedEvent.class));
    }

    @Test
    void reserveStockIgnoresDuplicateOrderCreatedEvent() {
        Product product = new Product("Keyboard", null, new BigDecimal("125.50"), 8);
        ReflectionTestUtils.setField(product, "id", 3L);
        StockReservation existingReservation = new StockReservation(44L, new BigDecimal("251.00"));
        OrderEvent event = new OrderEvent(44L, 7L, List.of(new OrderEvent.Item(3L, 2)), null, null);
        when(reservationRepository.findByOrderId(44L)).thenReturn(Optional.of(existingReservation));

        reservationService.reserveStock(event);

        assertEquals(8, product.getQuantity());
        verify(productRepository, never()).findAllByIdInForUpdate(anyCollection());
        verify(reservationRepository, never()).save(any(StockReservation.class));
        verify(eventPublisher, never()).publishStockReserved(any(StockReservedEvent.class));
    }

    @Test
    void releaseStockDoesNotReleaseTheSameReservationTwice() {
        Product product = new Product("Keyboard", null, new BigDecimal("125.50"), 4);
        ReflectionTestUtils.setField(product, "id", 3L);
        StockReservation reservation = new StockReservation(43L, new BigDecimal("251.00"));
        reservation.addItem(new StockReservationItem(3L, 2, new BigDecimal("125.50")));
        when(reservationRepository.findByOrderIdForUpdate(43L)).thenReturn(Optional.of(reservation));
        when(productRepository.findAllByIdInForUpdate(anyCollection())).thenReturn(List.of(product));
        OrderEvent event = new OrderEvent(43L, null, null, null, null);

        reservationService.releaseStock(event);
        reservationService.releaseStock(event);

        assertEquals(6, product.getQuantity());
        assertEquals(ReservationStatus.RELEASED, reservation.getStatus());
        verify(productRepository).findAllByIdInForUpdate(anyCollection());
        verify(reservationRepository, times(2)).findByOrderIdForUpdate(43L);
    }
}
