package com.ordersystem.order.mapper;

import com.ordersystem.order.dto.request.OrderItemRequest;
import com.ordersystem.order.dto.response.OrderItemResponse;
import com.ordersystem.order.dto.response.OrderResponse;
import com.ordersystem.order.entity.Order;
import com.ordersystem.order.entity.OrderItem;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class OrderMapper {
    public OrderResponse toResponse(Order order) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(this::toResponse)
                .toList();
        return new OrderResponse(
                order.getId(),
                order.getUserId(),
                order.getStatus(),
                order.getTotal(),
                order.getCreatedAt(),
                items
        );
    }

    public OrderItemResponse toResponse(OrderItem item) {
        BigDecimal subtotal = item.getUnitPrice() == null
                ? null
                : item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        return new OrderItemResponse(
                item.getId(),
                item.getProductId(),
                item.getQuantity(),
                item.getUnitPrice(),
                subtotal
        );
    }

    public OrderItem toEntity(OrderItemRequest request) {
        return new OrderItem(request.productId(), request.quantity());
    }
}
