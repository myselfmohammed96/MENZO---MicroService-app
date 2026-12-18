package com.menzo.Product_Service.review;

import com.example.productservice.catalog.common.CatalogErrorCode;
import com.example.productservice.catalog.common.CatalogException;
import com.example.productservice.commerce.config.CommerceProperties;
import com.example.productservice.commerce.review.ReviewClients.Purchase;
import com.example.productservice.commerce.review.ReviewDtos.*;
import com.menzo.Product_Service.repository.review.ReviewRepositories;
import feign.FeignException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Ratings and reviews. Only customers who RECEIVED the product (asked from order-service every time) can write one, within the review window.
 * Not transactional as a whole: remote calls and file writes happen outside the short database steps.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern(ReviewDtos.FMT);

    private final ReviewTxService tx;
    private final ReviewRepositories.Reviews reviews;
    private final ReviewRepositories.Images images;
    private final ReviewImageStorage storage;
    private final ReviewClients.OrderClient orders;
    private final ReviewClients.UserClient users;
    private final CommerceProperties props;
    private final Clock clock;

    // ================================================================== public

    public ReviewPage list(UUID productId, Integer rating, Boolean withImages, String sort, Integer page, Integer size) {
        if (rating != null && (rating < 1 || rating > 5)) {
            throw CatalogException.invalid("rating", "Rating must be between 1 and 5.");
        }
        int p = page == null || page < 0 ? 0 : page;
        int sz = size == null || size < 1 ? 10 : Math.min(size, 50);
        Specification<Review> spec = (root, q, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(cb.equal(root.get("productId"), productId));
            ps.add(cb.equal(root.get("status"), Review.Status.PUBLISHED));
            if (rating != null) {
                ps.add(cb.equal(root.get("rating"), rating));
            }
            if (Boolean.TRUE.equals(withImages)) {
                ps.add(cb.greaterThan(root.<Integer>get("imageCount"), 0));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Sort order = switch (sort == null ? "RECENT" : sort.toUpperCase(Locale.ROOT)) {
            case "HIGHEST" -> Sort.by(Sort.Order.desc("rating"), Sort.Order.desc("createdAt"));
            case "LOWEST" -> Sort.by(Sort.Order.asc("rating"), Sort.Order.desc("createdAt"));
            case "RECENT" -> Sort.by(Sort.Order.desc("createdAt"));
            default -> throw CatalogException.invalid("sort", "Sort by RECENT, HIGHEST or LOWEST.");
        };
        Page<Review> res = reviews.findAll(spec, PageRequest.of(p, sz, order));
        return new ReviewPage(summary(productId), views(res.getContent()), p, sz, res.getTotalElements(), res.getTotalPages());
    }

    public Summary summary(UUID productId) {
        RatingStats s = tx.statsOf(productId);
        Map<Integer, Integer> d = new LinkedHashMap<>();
        d.put(5, s.getC5());
        d.put(4, s.getC4());
        d.put(3, s.getC3());
        d.put(2, s.getC2());
        d.put(1, s.getC1());
        return new Summary(productId, s.average(), s.getRatingCount(), d);
    }

    // ================================================================== the customer

    public Mine mine(UUID productId, UUID userId) {
        Review existing = reviews.findMine(productId, userId).orElse(null);
        ReviewView view = existing == null ? null : views(List.of(existing)).get(0);
        String why = eligibilityProblem(productId, userId, null);
        return new Mine(why == null, why, view);
    }

    public ReviewView create(UUID productId, UUID userId, int rating, String title, String body, List<MultipartFile> files) {
        validate(rating, title, body);
        if (reviews.findMine(productId, userId).isPresent()) {
            throw new CatalogException(CatalogErrorCode.DUPLICATE_PRODUCT, "You have already reviewed this product. You can edit your review.");
        }
        Purchase purchase = purchase(productId, userId);
        String problem = eligibilityProblem(productId, userId, purchase);
        if (problem != null) {
            throw new CatalogException(CatalogErrorCode.REVIEW_NOT_ALLOWED, problem);
        }
        String name = displayName(userId);
        List<ReviewImageStorage.Prepared> prepared = storage.prepare(files, props.review().maxImages());
        List<ReviewImageStorage.Stored> stored = storage.write(prepared);
        try {
            Review r = tx.create(productId, userId, name, purchase.superSku(), rating, clean(title), clean(body),
                    stored.stream().map(s -> new ReviewTxService.ReviewStorageEntry(s.filename(), s.url())).toList());
            return views(List.of(r)).get(0);
        } catch (RuntimeException e) {
            stored.forEach(s -> storage.delete(s.filename()));              // nothing refers to these files: remove them
            throw e;
        }
    }

    public ReviewView update(UUID productId, UUID userId, int rating, String title, String body, List<UUID> removeImageIds, List<MultipartFile> files) {
        validate(rating, title, body);
        List<ReviewImageStorage.Prepared> prepared = storage.prepare(files, props.review().maxImages());
        List<ReviewImageStorage.Stored> stored = storage.write(prepared);
        try {
            ReviewTxService.Saved saved = tx.update(productId, userId, rating, clean(title), clean(body), removeImageIds,
                    stored.stream().map(s -> new ReviewTxService.ReviewStorageEntry(s.filename(), s.url())).toList(), props.review().maxImages());
            saved.removed().forEach(i -> storage.delete(i.getFilename()));
            return views(List.of(saved.review())).get(0);
        } catch (RuntimeException e) {
            stored.forEach(s -> storage.delete(s.filename()));
            throw e;
        }
    }

    public void delete(UUID productId, UUID userId) {
        tx.delete(productId, userId).forEach(i -> storage.delete(i.getFilename()));
    }

    // ================================================================== staff

    public AdminPage adminList(UUID productId, Review.Status status, Integer rating, Integer page, Integer size) {
        int p = page == null || page < 0 ? 0 : page;
        int sz = size == null || size < 1 ? 20 : Math.min(size, 100);
        Specification<Review> spec = (root, q, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (productId != null) {
                ps.add(cb.equal(root.get("productId"), productId));
            }
            if (status != null) {
                ps.add(cb.equal(root.get("status"), status));
            }
            if (rating != null) {
                ps.add(cb.equal(root.get("rating"), rating));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Page<Review> res = reviews.findAll(spec, PageRequest.of(p, sz, Sort.by(Sort.Direction.DESC, "createdAt")));
        List<AdminRow> rows = res.getContent().stream().map(r -> new AdminRow(r.getReviewId(), r.getProductId(), r.getUserId(), r.getRating(), r.getTitle(), r.getBody(),
                r.getStatus().name(), r.getHiddenReason(), r.getImageCount(), r.getCreatedAt())).toList();
        return new AdminPage(rows, p, sz, res.getTotalElements(), res.getTotalPages());
    }

    public AdminRow setHidden(UUID reviewId, boolean hidden, String reason, String actor) {
        Review r = tx.setHidden(reviewId, hidden, reason, actor);
        return new AdminRow(r.getReviewId(), r.getProductId(), r.getUserId(), r.getRating(), r.getTitle(), r.getBody(), r.getStatus().name(), r.getHiddenReason(), r.getImageCount(), r.getCreatedAt());
    }

    // ================================================================== helpers

    private Purchase purchase(UUID productId, UUID userId) {
        try {
            var env = orders.check(userId, productId);
            if (env == null || !env.success() || env.data() == null) {
                throw new CatalogException(CatalogErrorCode.INTERNAL_ERROR, "We couldn't check your purchase right now. Please try again.");
            }
            return env.data();
        } catch (FeignException e) {
            log.error("Purchase check failed for user {} product {}: {}", userId, productId, e.status());
            throw new CatalogException(CatalogErrorCode.INTERNAL_ERROR, "We couldn't check your purchase right now. Please try again shortly.", e);
        }
    }

    /** null = allowed. */
    private String eligibilityProblem(UUID productId, UUID userId, Purchase known) {
        Purchase p = known != null ? known : purchase(productId, userId);
        if (!p.purchased()) {
            return p.inTransit() ? "You can review this product once it is delivered." : "Only customers who bought this product can review it.";
        }
        if (p.deliveredAt() != null) {
            LocalDateTime delivered = LocalDateTime.parse(p.deliveredAt(), FMT);
            if (delivered.plus(props.review().reviewWindow()).isBefore(LocalDateTime.now(clock))) {
                return "The time to review this product has passed.";
            }
        }
        return null;
    }

    private String displayName(UUID userId) {
        try {
            var env = users.brief(userId);
            String name = env != null && env.data() != null ? env.data().name() : null;
            if (name == null || name.isBlank()) {
                return "MENZO customer";
            }
            String[] parts = name.trim().split("\\s+");
            return parts.length == 1 ? parts[0] : parts[0] + " " + parts[parts.length - 1].charAt(0) + ".";       // "Asha K." - never the full name
        } catch (RuntimeException e) {
            return "MENZO customer";
        }
    }

    private void validate(int rating, String title, String body) {
        if (rating < 1 || rating > 5) {
            throw CatalogException.invalid("rating", "Choose a rating from 1 to 5 stars.");
        }
        if (title != null && title.trim().length() > 120) {
            throw CatalogException.invalid("title", "Please keep the headline under 120 characters.");
        }
        if (body != null && body.trim().length() > props.review().maxTextLength()) {
            throw CatalogException.invalid("body", "Please keep your review under " + props.review().maxTextLength() + " characters.");
        }
    }

    private static String clean(String s) {
        if (s == null) {
            return null;
        }
        String t = s.replaceAll("\\p{Cntrl}&&[^\\r\\n\\t]", "").trim();
        return t.isEmpty() ? null : t;
    }

    private List<ReviewView> views(List<Review> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<ReviewImage>> imgs = images.findByReviews(list.stream().map(Review::getReviewId).toList()).stream().collect(Collectors.groupingBy(ReviewImage::getReviewId));
        return list.stream().map(r -> new ReviewView(r.getReviewId(), r.getRating(), r.getTitle(), r.getBody(), r.getReviewerName(), true, r.getSuperSku(),
                imgs.getOrDefault(r.getReviewId(), List.of()).stream().map(i -> new ImageView(i.getImageId(), i.getUrl())).toList(), r.getCreatedAt(),
                r.getUpdatedAt() != null && r.getCreatedAt() != null && r.getUpdatedAt().isAfter(r.getCreatedAt().plusMinutes(1)))).toList();
    }
}
