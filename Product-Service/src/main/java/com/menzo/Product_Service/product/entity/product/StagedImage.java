package com.menzo.Product_Service.product.entity.product;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * An uploaded, checked image that isn't attached to a product yet. The wizard uploads images as soon as they are picked, the
 * product/variant/draft APIs then refer to them by id. Unused ones expire (app.catalog.staged-image-ttl) and are cleaned up.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "staged_images", indexes = {
        @Index(
                name = "idx_staged_admin",
                columnList = "admin_id"
        ),
        @Index(
                name = "idx_staged_expires",
                columnList = "expires_at"
        )
})
public class StagedImage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID stagedImageId;

    @Column(name = "admin_id", nullable = false)
    private UUID adminId;

    @Column(nullable = false, length = 80)
    private String filename;

    @Column(nullable = false, length = 255)
    private String url;

    @Column(nullable = false, length = 255)
    private String thumbUrl;

    @Column(nullable = false, length = 64)
    private String sha256;

    private Integer width;

    private Integer height;

    private Long sizeBytes;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
