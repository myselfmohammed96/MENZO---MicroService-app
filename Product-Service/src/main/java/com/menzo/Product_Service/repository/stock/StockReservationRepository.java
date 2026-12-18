package com.menzo.Product_Service.repository.stock;

import com.menzo.Product_Service.entity.stock.StockReservation;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface StockReservationRepository extends JpaRepository<StockReservation, UUID> {


    List<StockReservation> findByCheckoutRef(String checkoutRef);


    @Query("""
            SELECT r.checkoutRef FROM StockReservation r 
                WHERE r.status = 'RESERVED' 
                    AND r.expiresAt < :now 
                GROUP BY r.checkoutRef
            """)
    List<String> findExpiredCheckouts(@Param("now") LocalDateTime now, Pageable page);
}
