package com.menzo.Product_Service.discount;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** One category / sub-category / colour / size / product / item the discount applies to. GLOBAL discounts have none. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "discount_targets",
        uniqueConstraints = @UniqueConstraint(name = "uk_discount_target", columnNames = {"discount_id", "target_id"}),
        indexes = @Index(name = "idx_discount_target_id", columnList = "target_id"))
public class DiscountTarget {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "row_id")
    private UUID rowId;

    @Column(name = "discount_id", nullable = false, updatable = false)
    private UUID discountId;

    @Column(name = "target_id", nullable = false, updatable = false)
    private UUID targetId;
}
