package com.menzo.Product_Service.product.entity.product;

import com.menzo.Product_Service.product.entity.variation.VariationOption;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** One colour of a product, identified by its super SKU (ends with the colour code). Images belong here; sizes (ProductItem) hang below. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "product_variants",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_variant_super_sku", columnNames = "super_sku"),
                @UniqueConstraint(name = "uk_variant_product_color", columnNames = {"product_id", "color_option_id"})
        },
        indexes = @Index(name = "idx_variant_product", columnList = "product_id, is_deleted, is_active"))
public class ProductVariant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "variant_id")
    private UUID variantId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, foreignKey = @ForeignKey(name = "fk_variant_product"))
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "color_option_id", nullable = false, foreignKey = @ForeignKey(name = "fk_variant_color"))
    private VariationOption color;

    @Column(name = "super_sku", nullable = false, length = 24, updatable = false)
    private String superSku;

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
}
