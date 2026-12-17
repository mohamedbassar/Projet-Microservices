package com.ordersystem.stock.repository;

import com.ordersystem.stock.entity.StockOrderRejection;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockOrderRejectionRepository extends JpaRepository<StockOrderRejection, Long> {
    boolean existsByOrderId(Long orderId);
}
