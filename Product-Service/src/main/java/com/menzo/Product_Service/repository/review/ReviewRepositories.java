package com.menzo.Product_Service.repository.review;

import com.menzo.Product_Service.review.RatingStats;
import com.menzo.Product_Service.review.Review;
import com.menzo.Product_Service.review.ReviewImage;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class ReviewRepositories {

    private ReviewRepositories() {
    }

    public interface Reviews extends JpaRepository<Review, UUID>, JpaSpecificationExecutor<Review> {

        @Query("select r from Review r where r.productId = :p and r.userId = :u")
        Optional<Review> findMine(@Param("p") UUID productId, @Param("u") UUID userId);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("select r from Review r where r.productId = :p and r.userId = :u")
        Optional<Review> lockMine(@Param("p") UUID productId, @Param("u") UUID userId);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("select r from Review r where r.reviewId = :id")
        Optional<Review> lockById(@Param("id") UUID reviewId);
    }

    public interface Images extends JpaRepository<ReviewImage, UUID> {

        @Query("select i from ReviewImage i where i.reviewId in :ids order by i.imageId")
        List<ReviewImage> findByReviews(@Param("ids") Collection<UUID> reviewIds);

        @Query("select i from ReviewImage i where i.reviewId = :id")
        List<ReviewImage> findByReview(@Param("id") UUID reviewId);
    }

    public interface Stats extends JpaRepository<RatingStats, UUID> {

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("select s from RatingStats s where s.productId = :p")
        Optional<RatingStats> lock(@Param("p") UUID productId);
    }
}
