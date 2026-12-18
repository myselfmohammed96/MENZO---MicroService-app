package com.menzo.Product_Service.review;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.UUID;

/** Running totals per product, so the page never has to scan every review. Changed only with the row locked. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "product_rating_stats")
public class RatingStats {

    @Id
    @Column(name = "product_id")
    private UUID productId;

    @Column(name = "rating_count", nullable = false)
    private int ratingCount;
    @Column(name = "rating_sum", nullable = false)
    private long ratingSum;
    @Column(nullable = false)
    private int c1;
    @Column(nullable = false)
    private int c2;
    @Column(nullable = false)
    private int c3;
    @Column(nullable = false)
    private int c4;
    @Column(nullable = false)
    private int c5;
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public static RatingStats empty(UUID productId) {
        RatingStats s = new RatingStats();
        s.productId = productId;
        return s;
    }

    public void add(int rating) {
        bump(rating, 1);
        ratingCount++;
        ratingSum += rating;
    }

    public void remove(int rating) {
        bump(rating, -1);
        ratingCount--;
        ratingSum -= rating;
    }

    private void bump(int rating, int by) {
        switch (rating) {
            case 1 -> c1 += by;
            case 2 -> c2 += by;
            case 3 -> c3 += by;
            case 4 -> c4 += by;
            case 5 -> c5 += by;
            default -> throw new IllegalArgumentException("rating " + rating);
        }
    }

    public BigDecimal average() {
        return ratingCount == 0 ? BigDecimal.ZERO.setScale(1) : BigDecimal.valueOf(ratingSum).divide(BigDecimal.valueOf(ratingCount), 1, RoundingMode.HALF_UP);
    }
}
