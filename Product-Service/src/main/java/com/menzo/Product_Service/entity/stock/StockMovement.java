package com.menzo.Product_Service.entity.stock;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** Append-only stock history for the commerce flows (reserve, release, return to shelf). refKey makes every movement happen at most once. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "stock_movements",
        uniqueConstraints = @UniqueConstraint(name = "uk_stock_move_key", columnNames = "ref_key"),
        indexes = @Index(name = "idx_stock_move_item", columnList = "item_id, created_at"))
public class StockMovement {

    public enum Reason { RESERVE, RELEASE, RESTOCK, EXPIRE }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "movement_id")
    private UUID movementId;

    @Column(name = "item_id", nullable = false)
    private UUID itemId;

    /** negative = taken from stock, positive = added back */
    @Column(nullable = false)
    private int delta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Reason reason;

    @Column(name = "ref_key", nullable = false, length = 140, updatable = false)
    private String refKey;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
