package com.ordersystem.stock.repository;

import com.ordersystem.stock.entity.ReservationStatus;
import com.ordersystem.stock.entity.StockReservation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StockReservationRepository extends JpaRepository<StockReservation, Long> {
    Optional<StockReservation> findByOrderId(Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select reservation from StockReservation reservation where reservation.orderId = :orderId")
    Optional<StockReservation> findByOrderIdForUpdate(@Param("orderId") Long orderId);

    @Query("""
            select case when count(item) > 0 then true else false end
            from StockReservationItem item
            where item.productId = :productId and item.reservation.status = :status
            """)
    boolean existsByProductIdAndStatus(
            @Param("productId") Long productId,
            @Param("status") ReservationStatus status
    );
}
