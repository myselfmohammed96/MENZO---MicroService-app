package com.menzo.Product_Service.service;

import com.example.productservice.commerce.config.CommerceProperties;
import com.example.productservice.commerce.discount.DiscountCache;
import com.example.productservice.commerce.discount.DiscountMath;
import com.example.productservice.commerce.pricing.PriceResolver;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/** Prices as the shopper sees them (discounts applied). Read-only; never writes. */
@Service
@RequiredArgsConstructor
public class PublicPriceService {

    @PersistenceContext
    private EntityManager em;
    private final PriceResolver resolver;
    private final DiscountCache cache;
    private final CommerceProperties props;

    public record Offer(UUID itemId, BigDecimal mrp, BigDecimal unitPrice, int percentOff, String label) {
    }

    /** Resolved price per item for every live item of the given products. */
    @Transactional(readOnly = true)
    public Map<UUID, List<Offer>> offersByProduct(Collection<UUID> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        List<Object[]> rows = em.createQuery("select i.itemId, v.variantId, v.color.optionId, i.size.optionId, p.productId, s.categoryId, c.categoryId, i.mrp, i.sellingPrice, i.minSellingPrice "
                + "from ProductItem i join i.variant v join v.product p join p.subCategory s join s.parentCategory c "
                + "where p.productId in :ids and i.deleted = false and i.active = true and v.deleted = false and v.active = true", Object[].class)
                .setParameter("ids", productIds).getResultList();
        List<PriceResolver.Input> inputs = new ArrayList<>(rows.size());
        Map<UUID, UUID> productOf = new HashMap<>();
        for (Object[] r : rows) {
            inputs.add(new PriceResolver.Input((UUID) r[0], (UUID) r[4], (UUID) r[1], (UUID) r[2], (UUID) r[3], (UUID) r[5], (UUID) r[6], (BigDecimal) r[7], (BigDecimal) r[8], (BigDecimal) r[9]));
            productOf.put((UUID) r[0], (UUID) r[4]);
        }
        Map<UUID, PriceResolver.Resolved> resolved = resolver.resolve(inputs);
        Map<UUID, List<Offer>> out = new HashMap<>();
        for (PriceResolver.Input in : inputs) {
            PriceResolver.Resolved res = resolved.get(in.itemId());
            out.computeIfAbsent(productOf.get(in.itemId()), k -> new ArrayList<>())
                    .add(new Offer(in.itemId(), in.mrp(), res.unitPrice(), res.discountPercent(), res.label()));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<Offer> offers(UUID productId) {
        return offersByProduct(List.of(productId)).getOrDefault(productId, List.of());
    }

    public int percentOff(BigDecimal mrp, BigDecimal price) {
        return DiscountMath.percentOffMrp(mrp, price);
    }
}
