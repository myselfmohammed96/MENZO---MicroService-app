package com.menzo.Product_Service.product.entity.product;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** The add-product wizard's state, saved by an admin to continue later. Private to that admin. Not validated as a product: it is just JSON. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "product_drafts", indexes = @Index(name = "idx_draft_admin", columnList = "admin_id, updated_at"))
public class ProductDraft {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID draftId;

    @Column(name = "admin_id", nullable = false)
    private UUID adminId;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false)
    private int step;

    @Lob
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String payload;

    /** comma separated staged image ids the payload refers to (so they are kept alive and can be checked on load) */
    @Column(length = 4000)
    private String stagedImageIds;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Version
    private Long version;
}
