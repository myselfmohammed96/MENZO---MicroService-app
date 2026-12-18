package com.menzo.Product_Service.repository.stock;

import com.menzo.Product_Service.entity.stock.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface StockMovementRepository extends JpaRepository<StockMovement, UUID> {

    boolean existsByRefKey(String refKey);
}
