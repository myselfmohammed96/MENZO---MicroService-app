package com.menzo.Product_Service.product.entity.product;

import com.menzo.Product_Service.product.dto.ApprovalStatus;
import com.menzo.Product_Service.product.entity.category.ProductCategory;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * The design (style) level: name, code, sub-category, descriptive data and the non-colour/size variations (ProductAttribute).
 * Colours live in ProductVariant, sizes in ProductItem.
 * Changes vs your entity: countryOfOrigin is just a country id owned by user-service (shared with addresses, no duplicate table);
 * manufacturer/packer are real Company rows; approvedBy is nullable (it can't have a value before approval) and joined by
 * approval_status + reviewed_by/at + rejection_reason; free_delivery added; optimistic-lock version; attributes_hash prevents
 * creating the same style twice.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "products",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_product_code", columnNames = "product_code"),
                @UniqueConstraint(name = "uk_product_style", columnNames = {"sub_category_id", "name_key", "attributes_hash", "delete_token"})
        },
        indexes = {
                @Index(name = "idx_product_status", columnList = "is_deleted, approval_status, is_active"),
                @Index(name = "idx_product_sub", columnList = "sub_category_id")
        })
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "product_id")
    private UUID productId;

    @Column(name = "product_code", nullable = false, length = 20, updatable = false)
    private String productCode;

    @Column(nullable = false, length = 150)
    private String productName;

    @Column(name = "name_key", nullable = false, length = 150)
    private String nameKey;

    @Column(name = "attributes_hash", nullable = false, length = 64)
    private String attributesHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sub_category_id", nullable = false, foreignKey = @ForeignKey(name = "fk_product_sub_category"))
    private ProductCategory subCategory;

    @Lob
    @Column(columnDefinition = "MEDIUMTEXT")
    private String productDescription;

    @Column(length = 120)
    private String genericName;

    /** grams */
    @Column(precision = 10, scale = 2)
    private BigDecimal itemWeight;

    @Column(name = "country_of_origin_id", nullable = false)
    private UUID countryOfOriginId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "manufacturer_id", nullable = false, foreignKey = @ForeignKey(name = "fk_product_manufacturer"))
    private Company manufacturer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "packer_id", foreignKey = @ForeignKey(name = "fk_product_packer"))
    private Company packer;

    @Column(nullable = false)
    private boolean podAvailable;

    @Column(nullable = false)
    private boolean freeDelivery;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 20)
    private ApprovalStatus approvalStatus = ApprovalStatus.PENDING_APPROVAL;

    private UUID submittedBy;

    private UUID reviewedBy;

    private LocalDateTime reviewedAt;

    @Column(length = 500)
    private String rejectionReason;

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted = false;

    private LocalDateTime deletedAt;

    @Column(name = "delete_token", nullable = false)
    private long deleteToken = 0L;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    @Version
    private Long version;
}
