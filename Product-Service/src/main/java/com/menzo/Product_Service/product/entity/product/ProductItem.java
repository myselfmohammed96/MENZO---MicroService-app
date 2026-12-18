package com.menzo.Product_Service.product.entity.product;

import com.menzo.Product_Service.product.entity.variation.VariationOption;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** One sellable unit: colour variant + size. sku = superSku + "-" + size code. Price and stock live here. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "product_items",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_product_item_sku", columnNames = "sku"),
                @UniqueConstraint(name = "uk_item_variant_size", columnNames = {"variant_id", "size_option_id"})
        },
        indexes = @Index(name = "idx_item_variant", columnList = "variant_id, is_deleted, is_active"))
public class ProductItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "item_id")
    private UUID itemId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variant_id", nullable = false, foreignKey = @ForeignKey(name = "fk_item_variant"))
    private ProductVariant variant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "size_option_id", nullable = false, foreignKey = @ForeignKey(name = "fk_item_size"))
    private VariationOption size;

    @Column(name = "sku", nullable = false, length = 32, updatable = false)
    private String sku;

    @Column(nullable = false)
    private int qtyInStock;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal sellingPrice;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal mrp;

    @Column(precision = 12, scale = 2)
    private BigDecimal minSellingPrice;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted = false;

    private LocalDateTime deletedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    @Version
    private Long version;
}
