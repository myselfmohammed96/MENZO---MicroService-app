package com.menzo.Product_Service.controller.review;

import com.menzo.Product_Service.review.ReviewService;
import com.menzo.Product_Service.global.dto.ApiResponse;
import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * Ratings and reviews.
 * Public: list (filter by stars / with photos) and summary. Signed-in customers: mine, write (multipart, optional photos), edit, delete.
 * Only customers who have received the product can write a review.
 */
@RestController
@RequestMapping("/api/v1/products/{productId}/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviews;

    @Value("${app.security.user-id-header:X-User-Id}")
    private String userIdHeader;

    @GetMapping
    public ResponseEntity<?> list(@PathVariable UUID productId, @RequestParam(required = false) Integer rating, @RequestParam(required = false) Boolean withImages,
                                  @RequestParam(required = false) String sort, @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return ResponseEntity.ok(ApiResponse.success("SUCCESS", "Reviews fetched.", reviews.list(productId, rating, withImages, sort, page, size)));
    }

    @GetMapping("/summary")
    public ResponseEntity<?> summary(@PathVariable UUID productId) {
        return ResponseEntity.ok(ApiResponse.success("SUCCESS", "Rating summary fetched.", reviews.summary(productId)));
    }

    /** Can I review this, and what did I write before? */
    @GetMapping("/mine")
    public ResponseEntity<?> mine(@PathVariable UUID productId, HttpServletRequest req) {
        return ResponseEntity.ok(ApiResponse.success("SUCCESS", "Your review status fetched.", reviews.mine(productId, user(req))));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> create(@PathVariable UUID productId, @RequestParam int rating, @RequestParam(required = false) String title, @RequestParam(required = false) String body,
                                    @RequestParam(value = "files", required = false) List<MultipartFile> files, HttpServletRequest req) {
        return ResponseEntity.status(201).body(ApiResponse.success("CREATED", "Thanks for your review!", reviews.create(productId, user(req), rating, title, body, files)));
    }

    @PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> update(@PathVariable UUID productId, @RequestParam int rating, @RequestParam(required = false) String title, @RequestParam(required = false) String body,
                                    @RequestParam(value = "removeImageIds", required = false) List<UUID> removeImageIds,
                                    @RequestParam(value = "files", required = false) List<MultipartFile> files, HttpServletRequest req) {
        return ResponseEntity.ok(ApiResponse.success("SUCCESS", "Your review is updated.", reviews.update(productId, user(req), rating, title, body, removeImageIds, files)));
    }

    @DeleteMapping
    public ResponseEntity<?> delete(@PathVariable UUID productId, HttpServletRequest req) {
        reviews.delete(productId, user(req));
        return ResponseEntity.ok(ApiResponse.success("SUCCESS", "Your review is deleted.", null));
    }

    private UUID user(HttpServletRequest req) {
        String raw = req.getHeader(userIdHeader);
        try {
            if (raw != null && !raw.isBlank()) {
                return UUID.fromString(raw.trim());
            }
        } catch (IllegalArgumentException ignored) {
            // fall through
        }
        throw new CatalogException(ErrorCode.UNAUTHENTICATED, "Please sign in.");
    }
}
