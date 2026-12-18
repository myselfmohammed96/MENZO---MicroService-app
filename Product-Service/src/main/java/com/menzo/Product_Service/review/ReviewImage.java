package com.menzo.Product_Service.review;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "product_review_images", indexes = @Index(name = "ix_review_image_review", columnList = "review_id"))
public class ReviewImage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "image_id")
    private UUID imageId;

    @Column(name = "review_id", nullable = false, updatable = false)
    private UUID reviewId;
    @Column(nullable = false, updatable = false, length = 400)
    private String url;
    @Column(nullable = false, updatable = false, length = 120)
    private String filename;
}
