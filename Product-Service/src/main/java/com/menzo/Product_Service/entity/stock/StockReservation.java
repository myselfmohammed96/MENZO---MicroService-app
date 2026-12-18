package com.menzo.Product_Service.entity.stock;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Stock set aside for one checkout. The quantity is taken off the item's stock when reserved and put back when released.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "stock_reservations",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_stock_res",
                columnNames = {"checkout_ref", "item_id"}
        ),
        indexes = @Index(
                name = "idx_stock_res_status",
                columnList = "status, expires_at"
        )
)
public class StockReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "reservation_id")
    private UUID reservationId;

    @Column(name = "checkout_ref", nullable = false, length = 64)
    private String checkoutRef;

    @Column(name = "item_id", nullable = false)
    private UUID itemId;

    @Column(nullable = false)
    private int quantity;


    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum Status {RESERVED, COMMITTED, RELEASED}
}
