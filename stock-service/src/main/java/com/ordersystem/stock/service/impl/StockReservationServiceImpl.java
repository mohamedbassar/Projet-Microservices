package com.ordersystem.stock.service.impl;

import com.ordersystem.stock.entity.Product;
import com.ordersystem.stock.entity.ReservationStatus;
import com.ordersystem.stock.entity.StockReservation;
import com.ordersystem.stock.entity.StockReservationItem;
import com.ordersystem.stock.entity.StockOrderRejection;
import com.ordersystem.stock.messaging.OrderEvent;
import com.ordersystem.stock.messaging.StockEventPublisher;
import com.ordersystem.stock.messaging.StockRejectedEvent;
import com.ordersystem.stock.messaging.StockReservedEvent;
import com.ordersystem.stock.repository.ProductRepository;
import com.ordersystem.stock.repository.StockOrderRejectionRepository;
import com.ordersystem.stock.repository.StockReservationRepository;
import com.ordersystem.stock.service.StockReservationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class StockReservationServiceImpl implements StockReservationService {
    private static final Logger logger = LoggerFactory.getLogger(StockReservationServiceImpl.class);

    private final ProductRepository productRepository;
    private final StockReservationRepository reservationRepository;
    private final StockOrderRejectionRepository rejectionRepository;
    private final StockEventPublisher eventPublisher;

    public StockReservationServiceImpl(
            ProductRepository productRepository,
            StockReservationRepository reservationRepository,
            StockOrderRejectionRepository rejectionRepository,
            StockEventPublisher eventPublisher
    ) {
        this.productRepository = productRepository;
        this.reservationRepository = reservationRepository;
        this.rejectionRepository = rejectionRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public void reserveStock(OrderEvent event) {
        validateOrderEvent(event);
        if (reservationRepository.findByOrderId(event.orderId()).isPresent()) {
            logger.info("Ignoring duplicate order.created event for order {}", event.orderId());
            return;
        }
        if (rejectionRepository.existsByOrderId(event.orderId())) {
            logger.info("Ignoring previously rejected order.created event for order {}", event.orderId());
            return;
        }

        Map<Long, Integer> requestedQuantities = aggregateItems(event);
        var products = productRepository.findAllByIdInForUpdate(requestedQuantities.keySet());
        Map<Long, Product> productsById = products.stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        if (productsById.size() != requestedQuantities.size()) {
            publishRejection(event, "One or more products do not exist");
            return;
        }

        for (Map.Entry<Long, Integer> requestedItem : requestedQuantities.entrySet()) {
            Product product = productsById.get(requestedItem.getKey());
            if (product.getQuantity() < requestedItem.getValue()) {
                publishRejection(event, "Insufficient stock for product " + product.getId());
                return;
            }
        }

        BigDecimal total = BigDecimal.ZERO;
        var reservedItems = new ArrayList<StockReservedEvent.Item>();
        var reservationItems = new ArrayList<StockReservationItem>();

        for (Map.Entry<Long, Integer> requestedItem : requestedQuantities.entrySet()) {
            Product product = productsById.get(requestedItem.getKey());
            Integer quantity = requestedItem.getValue();
            product.setQuantity(product.getQuantity() - quantity);
            total = total.add(product.getPrice().multiply(BigDecimal.valueOf(quantity)));
            reservationItems.add(new StockReservationItem(product.getId(), quantity, product.getPrice()));
            reservedItems.add(new StockReservedEvent.Item(product.getId(), quantity, product.getPrice()));
        }

        StockReservation reservation = new StockReservation(event.orderId(), total);
        reservationItems.forEach(reservation::addItem);
        reservationRepository.save(reservation);

        eventPublisher.publishStockReserved(new StockReservedEvent(
                event.orderId(),
                event.userId(),
                reservedItems,
                event.email(),
                total
        ));
    }

    @Override
    @Transactional
    public void releaseStock(OrderEvent event) {
        if (event == null || event.orderId() == null) {
            throw new IllegalArgumentException("payment.failed event must contain an orderId");
        }

        StockReservation reservation = reservationRepository.findByOrderIdForUpdate(event.orderId())
                .orElse(null);
        if (reservation == null) {
            logger.info("No stock reservation found for failed payment on order {}", event.orderId());
            return;
        }
        if (reservation.getStatus() == ReservationStatus.RELEASED) {
            logger.info("Ignoring duplicate payment.failed event for order {}", event.orderId());
            return;
        }

        var productIds = reservation.getItems().stream()
                .map(item -> item.getProductId())
                .distinct()
                .sorted()
                .toList();
        Map<Long, Product> productsById = productRepository.findAllByIdInForUpdate(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        if (productsById.size() != productIds.size()) {
            throw new IllegalStateException("A reserved product is missing while releasing order " + event.orderId());
        }

        reservation.getItems().forEach(item -> {
            Product product = productsById.get(item.getProductId());
            product.setQuantity(Math.addExact(product.getQuantity(), item.getQuantity()));
        });
        reservation.setStatus(ReservationStatus.RELEASED);
    }

    private Map<Long, Integer> aggregateItems(OrderEvent event) {
        Map<Long, Integer> quantitiesByProduct = new TreeMap<>();
        for (OrderEvent.Item item : event.items()) {
            if (item == null || item.productId() == null || item.productId() <= 0
                    || item.quantity() == null || item.quantity() <= 0) {
                throw new IllegalArgumentException("order.created items must contain positive product IDs and quantities");
            }
            quantitiesByProduct.merge(item.productId(), item.quantity(), Math::addExact);
        }
        return quantitiesByProduct;
    }

    private void validateOrderEvent(OrderEvent event) {
        if (event == null || event.orderId() == null || event.orderId() <= 0
                || event.items() == null || event.items().isEmpty()) {
            throw new IllegalArgumentException("order.created event must contain an orderId and at least one item");
        }
    }

    private void publishRejection(OrderEvent event, String reason) {
        rejectionRepository.save(new StockOrderRejection(event.orderId(), reason));
        eventPublisher.publishStockRejected(
                new StockRejectedEvent(event.orderId(), event.userId(), reason)
        );
    }
}
