package com.menzo.Product_Service.service;

import com.example.productservice.catalog.common.*;
import com.example.productservice.commerce.dto.CommerceDtos.Policy;
import com.example.productservice.commerce.entity.ItemPolicy;
import com.example.productservice.commerce.entity.ProductPolicy;
import com.example.productservice.commerce.repository.ItemPolicyRepository;
import com.example.productservice.commerce.repository.ProductPolicyRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Return / replacement rules. Item rule (if set) wins over the product rule, which wins over the defaults. */
@Service
@RequiredArgsConstructor
public class PolicyService {

    public static final Policy DEFAULT = new Policy(true, false, 7);

    public record ProductPolicyRequest(Boolean returnable, Boolean replaceable,
                                       @Min(value = 0, message = "Window must be 0-90 days.") @Max(value = 90, message = "Window must be 0-90 days.") Integer windowDays) {
    }

    public record PolicyView(Policy effective, String source, Boolean returnable, Boolean replaceable, Integer windowDays) {
    }

    @PersistenceContext
    private EntityManager em;
    private final ProductPolicyRepository products;
    private final ItemPolicyRepository items;

    @Transactional(readOnly = true)
    public PolicyView forProduct(UUID productId) {
        requireProduct(productId);
        return products.findById(productId)
                .map(p -> new PolicyView(new Policy(p.isReturnable(), p.isReplaceable(), p.getWindowDays()), "PRODUCT", p.isReturnable(), p.isReplaceable(), p.getWindowDays()))
                .orElse(new PolicyView(DEFAULT, "DEFAULT", null, null, null));
    }

    @Transactional
    public PolicyView setProduct(UUID productId, ProductPolicyRequest r) {
        requireProduct(productId);
        if (r.returnable() == null || r.replaceable() == null || r.windowDays() == null) {
            throw CatalogException.invalid("policy", "returnable, replaceable and windowDays are all required.");
        }
        ProductPolicy p = products.findById(productId).orElseGet(() -> {
            ProductPolicy n = new ProductPolicy();
            n.setProductId(productId);
            return n;
        });
        p.setReturnable(r.returnable());
        p.setReplaceable(r.replaceable());
        p.setWindowDays(r.windowDays());
        try {
            products.saveAndFlush(p);
        } catch (DataIntegrityViolationException e) {
            throw new CatalogException(CatalogErrorCode.CONCURRENT_UPDATE, "Someone else changed this policy at the same time. Please try again.");
        }
        return forProduct(productId);
    }

    @Transactional(readOnly = true)
    public PolicyView forItem(UUID itemId) {
        UUID productId = productOf(itemId);
        ItemPolicy ip = items.findById(itemId).orElse(null);
        Policy base = forProduct(productId).effective();
        if (ip == null) {
            return new PolicyView(base, "INHERITED", null, null, null);
        }
        return new PolicyView(new Policy(ip.getReturnable() != null ? ip.getReturnable() : base.returnable(),
                ip.getReplaceable() != null ? ip.getReplaceable() : base.replaceable(),
                ip.getWindowDays() != null ? ip.getWindowDays() : base.windowDays()), "ITEM", ip.getReturnable(), ip.getReplaceable(), ip.getWindowDays());
    }

    /** Any field left null falls back to the product rule. */
    @Transactional
    public PolicyView setItem(UUID itemId, ProductPolicyRequest r) {
        productOf(itemId);
        if (r.returnable() == null && r.replaceable() == null && r.windowDays() == null) {
            throw CatalogException.invalid("policy", "Set at least one of returnable, replaceable or windowDays.");
        }
        ItemPolicy p = items.findById(itemId).orElseGet(() -> {
            ItemPolicy n = new ItemPolicy();
            n.setItemId(itemId);
            return n;
        });
        p.setReturnable(r.returnable());
        p.setReplaceable(r.replaceable());
        p.setWindowDays(r.windowDays());
        try {
            items.saveAndFlush(p);
        } catch (DataIntegrityViolationException e) {
            throw new CatalogException(CatalogErrorCode.CONCURRENT_UPDATE, "Someone else changed this policy at the same time. Please try again.");
        }
        return forItem(itemId);
    }

    @Transactional
    public void clearItem(UUID itemId) {
        items.findById(itemId).ifPresent(items::delete);
    }

    private void requireProduct(UUID id) {
        Long n = em.createQuery("select count(p) from Product p where p.productId = :id and p.deleted = false", Long.class).setParameter("id", id).getSingleResult();
        if (n == 0) {
            throw new CatalogException(CatalogErrorCode.PRODUCT_NOT_FOUND, "Product not found.");
        }
    }

    private UUID productOf(UUID itemId) {
        return em.createQuery("select v.product.productId from ProductItem i join i.variant v where i.itemId = :id and i.deleted = false", UUID.class)
                .setParameter("id", itemId).getResultStream().findFirst()
                .orElseThrow(() -> new CatalogException(CatalogErrorCode.ITEM_NOT_FOUND, "Size not found."));
    }
}
