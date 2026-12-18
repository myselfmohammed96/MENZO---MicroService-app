package com.menzo.Product_Service.review;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** One review per customer per product (they can edit it). Only customers who received the product can write one. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "product_reviews",
        uniqueConstraints = @UniqueConstraint(name = "uk_review_product_user", columnNames = {"product_id", "user_id"}),
        indexes = {@Index(name = "ix_review_product", columnList = "product_id,status,rating"), @Index(name = "ix_review_user", columnList = "user_id")})
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "review_id")
    private UUID reviewId;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    /** the colour the customer bought, so the page can say "Navy, size M" */
    @Column(name = "super_sku", length = 60)
    private String superSku;

    @Column(name = "reviewer_name", nullable = false, length = 80)
    private String reviewerName;

    @Column(nullable = false)
    private int rating;

    @Column(length = 120)
    private String title;

    @Column(length = 4000)
    private String body;

    @Column(name = "image_count", nullable = false)
    private int imageCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Status status = Status.PUBLISHED;

    @Column(name = "hidden_reason", length = 300)
    private String hiddenReason;

    @Column(name = "hidden_by", length = 100)
    private String hiddenBy;

    @Version
    private long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum Status {PUBLISHED, HIDDEN}
}
