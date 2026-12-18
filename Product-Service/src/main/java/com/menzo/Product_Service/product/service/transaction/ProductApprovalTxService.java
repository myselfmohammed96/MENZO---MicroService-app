package com.menzo.Product_Service.product.service.transaction;

import com.menzo.Product_Service.global.config.CatalogProperties;
import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.common.Text;
import com.menzo.Product_Service.product.dto.ApprovalStatus;
import com.menzo.Product_Service.product.dto.product.response.admin.Readiness;
import com.menzo.Product_Service.product.entity.product.Product;
import com.menzo.Product_Service.product.service.ReadinessChecker;
import com.menzo.Product_Service.product.service.Written;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductApprovalTxService {

    private final ProductTxUtilProvider util;
    private final ReadinessChecker readiness;
    private final CatalogProperties props;
    private final Clock clock;


    /**
     * Resubmit rejected product for approval
     */
    @Transactional
    public Written submit(UUID productId, UUID adminId) {
        Product product = util.lock(productId);
        if (product.getApprovalStatus() != ApprovalStatus.REJECTED) {
            throw new CatalogException(ErrorCode.INVALID_STATE, "Only a rejected product can be sent for approval again.");
        }
        checkReadiness(productId);
        product.setApprovalStatus(ApprovalStatus.PENDING_APPROVAL);
        product.setSubmittedBy(adminId);
        product.setRejectionReason(null);
        product.setReviewedBy(null);
        product.setReviewedAt(null);
        return Written.of(productId);
    }


    /**
     * Approve pending product
     */
    @Transactional
    public Written approve(UUID productId, UUID adminId) {
        Product product = util.lock(productId);
        if (product.getApprovalStatus() == ApprovalStatus.APPROVED) {
            return Written.of(productId);
        }
        if (product.getApprovalStatus() != ApprovalStatus.PENDING_APPROVAL) {
            throw new CatalogException(ErrorCode.INVALID_STATE, "Only a product that is waiting for approval can be approved.");
        }
        if (!props.allowSelfApproval() && adminId.equals(product.getSubmittedBy())) {
            throw new CatalogException(ErrorCode.SELF_APPROVAL_NOT_ALLOWED, "A product must be approved by someone other than the person who submitted it.");
        }
        checkReadiness(productId);
        product.setApprovalStatus(ApprovalStatus.APPROVED);
        product.setReviewedBy(adminId);
        product.setReviewedAt(LocalDateTime.now(clock));
        product.setRejectionReason(null);
        log.info("Product approved, id={}, by={}", productId, adminId);
        return Written.of(productId);
    }


    /**
     * Reject product approval: pending or approved products can be rejected
     * (ie: can also take a live product down)
     */
    @Transactional
    public Written reject(UUID productId, UUID adminId, String reason) {
        Product product = util.lock(productId);
        if (product.getApprovalStatus() == ApprovalStatus.REJECTED) {
            return Written.of(productId);
        }
        product.setApprovalStatus(ApprovalStatus.REJECTED);
        product.setReviewedBy(adminId);
        product.setReviewedAt(LocalDateTime.now(clock));
        product.setRejectionReason(Text.clean(reason));
        log.info("Product rejected, id={}, by={}", productId, adminId);
        return Written.of(productId);
    }


    //  ------------------------------------------------------------------- helpers

    /**
     * checks if product is ready to be submitted/approved
     * throws if not ready
     */
    private void checkReadiness(UUID productId) {
        Readiness r = readiness.check(productId);
        if (!r.ready()) {
            throw new CatalogException(ErrorCode.INCOMPLETE_PRODUCT, "This product is not complete yet.").withData(r);
        }
    }
}
