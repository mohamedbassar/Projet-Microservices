package com.ordersystem.order.service;

import com.ordersystem.order.dto.request.CreateOrderRequest;
import com.ordersystem.order.dto.response.OrderResponse;
import com.ordersystem.order.entity.OrderStatus;

import java.util.List;

public interface OrderService {
    OrderResponse createOrder(CreateOrderRequest request);

    OrderResponse getOrderById(Long id);

    List<OrderResponse> getOrdersByUserId(Long userId);

    List<OrderResponse> getAllOrders();

    void updateStatus(Long orderId, OrderStatus status);
}
