package com.menzo.Product_Service.product.entity.product;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * An image of one colour variant (3-9 of them, one primary). Your item_image_configuration many-to-many is gone: images are per
 * colour, not per size, and the (super_sku, image_url) string columns became a real foreign key.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "product_images",
        uniqueConstraints = @UniqueConstraint(name = "uk_image_variant_hash", columnNames = {"variant_id", "sha256"}),
        indexes = @Index(name = "idx_image_variant", columnList = "variant_id, image_order"))
public class ProductImage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "product_image_id")
    private UUID productImageId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variant_id", nullable = false, foreignKey = @ForeignKey(name = "fk_image_variant"))
    private ProductVariant variant;

    @Column(nullable = false, length = 80)
    private String imageFilename;

    @Column(nullable = false, length = 255)
    private String imageUrl;

    @Column(nullable = false, length = 255)
    private String thumbUrl;

    @Column(name = "sha256", nullable = false, length = 64)
    private String sha256;

    private Integer width;
    private Integer height;

    @Column(name = "image_order", nullable = false)
    private int imageOrder;

    @Column(name = "is_primary", nullable = false)
    private boolean primaryImage;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
