package com.ordersystem.order.service.impl;

import com.ordersystem.order.dto.request.CreateOrderRequest;
import com.ordersystem.order.dto.response.OrderResponse;
import com.ordersystem.order.entity.Order;
import com.ordersystem.order.entity.OrderItem;
import com.ordersystem.order.entity.OrderStatus;
import com.ordersystem.order.exception.OrderNotFoundException;
import com.ordersystem.order.mapper.OrderMapper;
import com.ordersystem.order.messaging.OrderEventPublisher;
import com.ordersystem.order.repository.OrderRepository;
import com.ordersystem.order.service.OrderService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class OrderServiceImpl implements OrderService {
    private final OrderRepository orderRepository;
    private final OrderMapper orderMapper;
    private final OrderEventPublisher eventPublisher;

    public OrderServiceImpl(
            OrderRepository orderRepository,
            OrderMapper orderMapper,
            OrderEventPublisher eventPublisher
    ) {
        this.orderRepository = orderRepository;
        this.orderMapper = orderMapper;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        Order order = new Order(request.userId());
        for (var itemRequest : request.items()) {
            OrderItem item = orderMapper.toEntity(itemRequest);
            order.addItem(item);
        }
        Order savedOrder = orderRepository.saveAndFlush(order);
        eventPublisher.publishOrderCreated(savedOrder);
        return orderMapper.toResponse(savedOrder);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id) {
        return orderMapper.toResponse(findOrder(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByUserId(Long userId) {
        return orderRepository.findAllByUserId(userId).stream()
                .map(orderMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAll().stream()
                .map(orderMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public void updateStatus(Long orderId, OrderStatus status) {
        Order order = findOrder(orderId);
        order.setStatus(status);
        if (status == OrderStatus.CONFIRMED) {
            eventPublisher.publishOrderConfirmed(order);
        } else if (status == OrderStatus.CANCELLED) {
            eventPublisher.publishOrderCancelled(order);
        }
    }

    private Order findOrder(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException("Order not found with id: " + id));
    }
}
