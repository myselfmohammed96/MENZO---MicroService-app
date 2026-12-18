package com.menzo.Product_Service.review;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ReviewDtos {

    private ReviewDtos() {
    }

    public static final String FMT = "dd-MM-yyyy HH:mm:ss";

    public record ImageView(
            UUID imageId,
            String url
    ) {
    }

    public record ReviewView(
            UUID reviewId,
            int rating,
            String title,
            String body,
            String reviewerName,
            boolean verifiedPurchase,
            String superSku,
            List<ImageView> images,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = FMT)
            LocalDateTime createdAt,
            boolean edited
    ) {
    }

    public record Summary(
            UUID productId,
            BigDecimal average,
            int count,
            Map<Integer, Integer> distribution
    ) {
    }

    public record ReviewPage(
            Summary summary,
            List<ReviewView> items,
            int page,
            int size,
            long totalItems,
            int totalPages
    ) {
    }

    /** canReview false -> reason says why (not bought yet, not delivered yet, window closed). review = what they wrote before, if anything. */
    public record Mine(
            boolean canReview,
            String reason,
            ReviewView review
    ) {
    }

    public record AdminRow(
            UUID reviewId,
            UUID productId,
            UUID userId,
            int rating,
            String title,
            String body,
            String status,
            String hiddenReason,
            int imageCount,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = FMT)
            LocalDateTime createdAt
    ) {
    }

    public record AdminPage(
            List<AdminRow> items,
            int page,
            int size,
            long totalItems,
            int totalPages
    ) {
    }

    public record HideRequest(
            Boolean hidden,
            String reason
    ) {
    }
}
