package com.menzo.Product_Service.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** Return / replacement rules of a product. No row = defaults (returnable, not replaceable, 7 days). Separate table: no edit to Product. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "product_policies")
public class ProductPolicy {

    @Id
    @Column(name = "product_id")
    private UUID productId;

    @Column(nullable = false)
    private boolean returnable = true;

    @Column(nullable = false)
    private boolean replaceable = false;

    @Column(name = "window_days", nullable = false)
    private int windowDays = 7;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
