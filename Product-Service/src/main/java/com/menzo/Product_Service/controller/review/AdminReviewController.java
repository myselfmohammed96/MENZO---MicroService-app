package com.menzo.Product_Service.controller.review;

import com.menzo.Product_Service.review.Review;
import com.menzo.Product_Service.review.ReviewDtos.HideRequest;
import com.menzo.Product_Service.review.ReviewService;
import com.menzo.Product_Service.global.dto.ApiResponse;
import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.product.common.AdminIdResolver;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Review moderation for staff. Reached only through admin-service. */
@RestController
@RequestMapping("/internal/v1/admin/catalog/reviews")
@RequiredArgsConstructor
public class AdminReviewController {

    private final ReviewService reviews;
    private final AdminIdResolver admin;

    @GetMapping
    public ResponseEntity<?> list(@RequestParam(required = false) UUID productId, @RequestParam(required = false) Review.Status status, @RequestParam(required = false) Integer rating,
                                  @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size, HttpServletRequest req) {
        admin.resolve(req);
        return ResponseEntity.ok(ApiResponse.success("SUCCESS", "Reviews fetched.", reviews.adminList(productId, status, rating, page, size)));
    }

    /** hidden=true takes it off the product page and out of the rating; hidden=false brings it back. */
    @PatchMapping("/{reviewId}/status")
    public ResponseEntity<?> hide(@PathVariable UUID reviewId, @RequestBody HideRequest r, HttpServletRequest req) {
        UUID by = admin.resolve(req);
        if (r == null || r.hidden() == null) {
            throw CatalogException.invalid("hidden", "hidden is required.");
        }
        if (r.hidden() && (r.reason() == null || r.reason().trim().length() < 5)) {
            throw CatalogException.invalid("reason", "Give a reason for hiding this review.");
        }
        return ResponseEntity.ok(ApiResponse.success("SUCCESS", r.hidden() ? "Review hidden." : "Review restored.",
                reviews.setHidden(reviewId, r.hidden(), r.reason() == null ? null : r.reason().trim(), "staff:" + by)));
    }
}
