package com.menzo.Product_Service.review;

import com.example.productservice.catalog.common.CatalogErrorCode;
import com.example.productservice.catalog.common.CatalogException;
import com.menzo.Product_Service.repository.review.ReviewRepositories;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Review writes, one short transaction each. The product's rating totals are always changed in the same transaction, with their row locked. */
@Service
@RequiredArgsConstructor
public class ReviewTxService {

    private final ReviewRepositories.Reviews reviews;
    private final ReviewRepositories.Images images;
    private final ReviewRepositories.Stats stats;
    private final StatsCreator creator;
    private final Clock clock;

    public record Saved(Review review, List<ReviewImage> removed) {
    }

    /** Own transaction so that losing a creation race does not poison the caller's transaction. */
    @Service
    @RequiredArgsConstructor
    public static class StatsCreator {

        private final ReviewRepositories.Stats stats;

        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public void ensure(UUID productId) {
            if (stats.findById(productId).isEmpty()) {
                try {
                    stats.saveAndFlush(RatingStats.empty(productId));
                } catch (DataIntegrityViolationException race) {
                    // someone else created it first: fine
                }
            }
        }
    }

    @Transactional
    public Review create(UUID productId, UUID userId, String reviewerName, String superSku, int rating, String title, String body, List<ReviewStorageEntry> files) {
        creator.ensure(productId);
        RatingStats s = stats.lock(productId).orElseThrow();
        if (reviews.findMine(productId, userId).isPresent()) {
            throw new CatalogException(CatalogErrorCode.DUPLICATE_PRODUCT, "You have already reviewed this product. You can edit your review.");
        }
        Review r = new Review();
        r.setProductId(productId);
        r.setUserId(userId);
        r.setReviewerName(reviewerName);
        r.setSuperSku(superSku);
        r.setRating(rating);
        r.setTitle(title);
        r.setBody(body);
        r.setImageCount(files.size());
        Review saved = reviews.saveAndFlush(r);
        attach(saved, files);
        s.add(rating);
        s.setUpdatedAt(LocalDateTime.now(clock));
        return saved;
    }

    /** removeIds: photos to drop. newFiles: photos to add. The total can never pass the limit. */
    @Transactional
    public Saved update(UUID productId, UUID userId, int rating, String title, String body, List<UUID> removeIds, List<ReviewStorageEntry> newFiles, int maxImages) {
        creator.ensure(productId);
        RatingStats s = stats.lock(productId).orElseThrow();
        Review r = reviews.lockMine(productId, userId).orElseThrow(() -> new CatalogException(CatalogErrorCode.REVIEW_NOT_FOUND, "You haven't reviewed this product yet."));
        List<ReviewImage> current = images.findByReview(r.getReviewId());
        List<ReviewImage> toRemove = current.stream().filter(i -> removeIds != null && removeIds.contains(i.getImageId())).toList();
        int after = current.size() - toRemove.size() + newFiles.size();
        if (after > maxImages) {
            throw CatalogException.invalid("files", "A review can have up to " + maxImages + " photos.");
        }
        if (r.getStatus() == Review.Status.PUBLISHED && r.getRating() != rating) {
            s.remove(r.getRating());
            s.add(rating);
            s.setUpdatedAt(LocalDateTime.now(clock));
        }
        r.setRating(rating);
        r.setTitle(title);
        r.setBody(body);
        images.deleteAll(toRemove);
        attach(r, newFiles);
        r.setImageCount(after);
        return new Saved(reviews.saveAndFlush(r), toRemove);
    }

    @Transactional
    public List<ReviewImage> delete(UUID productId, UUID userId) {
        creator.ensure(productId);
        RatingStats s = stats.lock(productId).orElseThrow();
        Review r = reviews.lockMine(productId, userId).orElseThrow(() -> new CatalogException(CatalogErrorCode.REVIEW_NOT_FOUND, "You haven't reviewed this product yet."));
        if (r.getStatus() == Review.Status.PUBLISHED) {
            s.remove(r.getRating());
            s.setUpdatedAt(LocalDateTime.now(clock));
        }
        List<ReviewImage> imgs = images.findByReview(r.getReviewId());
        images.deleteAll(imgs);
        reviews.delete(r);
        return imgs;
    }

    /** Staff hide a review (it stops counting in the rating) or bring it back. */
    @Transactional
    public Review setHidden(UUID reviewId, boolean hidden, String reason, String actor) {
        Review peek = reviews.findById(reviewId).orElseThrow(() -> new CatalogException(CatalogErrorCode.REVIEW_NOT_FOUND, "Review not found."));
        creator.ensure(peek.getProductId());
        RatingStats s = stats.lock(peek.getProductId()).orElseThrow();
        Review r = reviews.lockById(reviewId).orElseThrow();
        boolean wasPublished = r.getStatus() == Review.Status.PUBLISHED;
        if (hidden && wasPublished) {
            s.remove(r.getRating());
            r.setStatus(Review.Status.HIDDEN);
            r.setHiddenReason(reason);
            r.setHiddenBy(actor);
        } else if (!hidden && !wasPublished) {
            s.add(r.getRating());
            r.setStatus(Review.Status.PUBLISHED);
            r.setHiddenReason(null);
            r.setHiddenBy(null);
        }
        s.setUpdatedAt(LocalDateTime.now(clock));
        return reviews.saveAndFlush(r);
    }

    public record ReviewStorageEntry(String filename, String url) {
    }

    private void attach(Review r, List<ReviewStorageEntry> files) {
        for (ReviewStorageEntry f : files) {
            ReviewImage i = new ReviewImage();
            i.setReviewId(r.getReviewId());
            i.setFilename(f.filename());
            i.setUrl(f.url());
            images.save(i);
        }
    }

    @Transactional(readOnly = true)
    public RatingStats statsOf(UUID productId) {
        return stats.findById(productId).orElse(RatingStats.empty(productId));
    }
}
