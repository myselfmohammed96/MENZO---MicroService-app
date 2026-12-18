package com.menzo.Product_Service.service;

//import com.example.productservice.catalog.entity.*;
//import com.example.productservice.catalog.repository.ImageRepository;
//import com.example.productservice.commerce.dto.CommerceDtos.*;
//import com.example.productservice.commerce.entity.ItemPolicy;
//import com.example.productservice.commerce.entity.ProductPolicy;
//import com.example.productservice.commerce.pricing.PriceResolver;
//import com.example.productservice.commerce.repository.ItemPolicyRepository;
//import com.example.productservice.commerce.repository.ProductPolicyRepository;
import com.menzo.Product_Service.dto.CommerceDtos;
import com.menzo.Product_Service.entity.ItemPolicy;
import com.menzo.Product_Service.entity.ProductPolicy;
import com.menzo.Product_Service.service.resolver.PriceResolver;
import com.menzo.Product_Service.repository.ItemPolicyRepository;
import com.menzo.Product_Service.repository.ProductPolicyRepository;
import com.menzo.Product_Service.dep.Product.Entity.ProductItem;
import com.menzo.Product_Service.product.entity.product.ProductVariant;
import com.menzo.Product_Service.repository.product.ImageRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Read model for the order side (cart, checkout, orders). One call returns price, stock, availability and policy for many items, so
 * callers never loop. Unknown ids are returned as not purchasable, never silently dropped.
 */
@Service
@RequiredArgsConstructor
public class CommerceLookupService {

    private static final CommerceDtos.Policy DEFAULT_POLICY = new CommerceDtos.Policy(true, false, 7);

    @PersistenceContext
    private EntityManager em;
    private final ImageRepository images;
    private final ProductPolicyRepository productPolicies;
    private final ItemPolicyRepository itemPolicies;
    private final PriceResolver prices;

    // ------------------------------------------------------------------ items

    @Transactional(readOnly = true)
    public List<CommerceDtos.ItemSnapshot> items(Collection<UUID> ids) {
        List<UUID> wanted = new ArrayList<>(new LinkedHashSet<>(ids));
        if (wanted.isEmpty()) {
            return List.of();
        }
        List<ProductItem> found = em.createQuery("select i from ProductItem i join fetch i.size join fetch i.variant v join fetch v.color "
                + "join fetch v.product p join fetch p.subCategory s join fetch s.parentCategory c where i.itemId in :ids", ProductItem.class)
                .setParameter("ids", wanted).getResultList();
        Map<UUID, ProductItem> byId = found.stream().collect(Collectors.toMap(ProductItem::getItemId, i -> i));

        Map<UUID, String[]> imageByVariant = primaryImages(found.stream().map(i -> i.getVariant().getVariantId()).collect(Collectors.toSet()));
        Map<UUID, ProductPolicy> pp = productPolicies.findAllById(found.stream().map(i -> i.getVariant().getProduct().getProductId()).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(ProductPolicy::getProductId, x -> x));
        Map<UUID, ItemPolicy> ip = itemPolicies.findAllById(byId.keySet()).stream().collect(Collectors.toMap(ItemPolicy::getItemId, x -> x));

        List<PriceResolver.Input> inputs = found.stream().map(i -> {
            ProductVariant v = i.getVariant();
            Product p = v.getProduct();
            return new PriceResolver.Input(i.getItemId(), p.getProductId(), v.getVariantId(), v.getColor().getOptionId(), i.getSize().getOptionId(),
                    p.getSubCategory().getCategoryId(), p.getSubCategory().getParentCategory().getCategoryId(), i.getMrp(), i.getSellingPrice(), i.getMinSellingPrice());
        }).toList();
        Map<UUID, PriceResolver.Resolved> resolved = prices.resolve(inputs);

        List<ItemSnapshot> out = new ArrayList<>();
        for (UUID id : wanted) {
            ProductItem i = byId.get(id);
            if (i == null) {
                out.add(missing(id));
                continue;
            }
            ProductVariant v = i.getVariant();
            Product p = v.getProduct();
            ProductCategory sub = p.getSubCategory();
            String reason = unavailableReason(i, v, p, sub);
            PriceResolver.Resolved r = resolved.get(id);
            BigDecimal unit = r == null ? i.getSellingPrice() : r.unitPrice();
            String[] img = imageByVariant.get(v.getVariantId());
            out.add(new ItemSnapshot(i.getItemId(), p.getProductId(), p.getProductCode(), p.getProductName(), v.getSuperSku(), i.getSku(),
                    sub.getParentCategory().getCategoryId(), sub.getCategoryId(), sub.getParentCategory().getCategoryName(), sub.getCategoryName(),
                    v.getColor().getOptionId(), v.getColor().getOptionValue(), v.getColor().getHexCode(), i.getSize().getOptionId(), i.getSize().getOptionValue(),
                    img == null ? null : img[0], img == null ? null : img[1],
                    i.getMrp(), i.getSellingPrice(), unit, r == null ? percentOff(i.getMrp(), unit) : r.discountPercent(), r == null ? null : r.label(), r == null ? null : r.discountId(),
                    reason == null ? i.getQtyInStock() : 0, reason == null && i.getQtyInStock() > 0, reason != null ? reason : (i.getQtyInStock() > 0 ? null : "OUT_OF_STOCK"),
                    p.isFreeDelivery(), p.isPodAvailable(), p.getItemWeight(), policy(pp.get(p.getProductId()), ip.get(i.getItemId())), i.getVersion()));
        }
        return out;
    }

    // ------------------------------------------------------------------ cards (wishlist, share)

    @Transactional(readOnly = true)
    public List<ProductCard> cards(List<CardKey> keys) {
        Set<String> skus = keys.stream().map(CardKey::superSku).collect(Collectors.toSet());
        List<ProductVariant> variants = em.createQuery("select v from ProductVariant v join fetch v.color join fetch v.product p join fetch p.subCategory s join fetch s.parentCategory c "
                + "where v.superSku in :skus", ProductVariant.class).setParameter("skus", skus).getResultList();
        Map<String, ProductVariant> bySku = variants.stream().collect(Collectors.toMap(ProductVariant::getSuperSku, v -> v));
        List<UUID> vids = variants.stream().map(ProductVariant::getVariantId).toList();
        List<ProductItem> allItems = vids.isEmpty() ? List.of() : em.createQuery("select i from ProductItem i join fetch i.size where i.variant.variantId in :v and i.deleted = false and i.active = true "
                + "order by i.size.sortOrder", ProductItem.class).setParameter("v", vids).getResultList();
        Map<UUID, List<ProductItem>> itemsByVariant = allItems.stream().collect(Collectors.groupingBy(i -> i.getVariant().getVariantId(), LinkedHashMap::new, Collectors.toList()));
        Map<UUID, PriceResolver.Resolved> resolved = prices.resolve(variants.stream().flatMap(v -> itemsByVariant.getOrDefault(v.getVariantId(), List.of()).stream().map(i -> {
            Product p = v.getProduct();
            return new PriceResolver.Input(i.getItemId(), p.getProductId(), v.getVariantId(), v.getColor().getOptionId(), i.getSize().getOptionId(),
                    p.getSubCategory().getCategoryId(), p.getSubCategory().getParentCategory().getCategoryId(), i.getMrp(), i.getSellingPrice(), i.getMinSellingPrice());
        })).toList());
        Map<UUID, String[]> imageByVariant = primaryImages(new HashSet<>(vids));

        List<ProductCard> out = new ArrayList<>();
        for (CardKey k : keys) {
            ProductVariant v = bySku.get(k.superSku());
            if (v == null || !v.getProduct().getProductId().equals(k.productId())) {
                out.add(new ProductCard(k.productId(), null, null, k.superSku(), null, null, null, null, null, null, null, 0, false, false, List.of()));
                continue;
            }
            Product p = v.getProduct();
            ProductCategory sub = p.getSubCategory();
            boolean visible = !v.isDeleted() && v.isActive() && !p.isDeleted() && p.isActive() && p.getApprovalStatus() == ApprovalStatus.APPROVED
                    && !sub.isDeleted() && sub.isActive() && !sub.getParentCategory().isDeleted() && sub.getParentCategory().isActive();
            List<ProductItem> its = visible ? itemsByVariant.getOrDefault(v.getVariantId(), List.of()) : List.of();
            visible = visible && !its.isEmpty();
            List<CardSize> sizes = its.stream().map(i -> new CardSize(i.getItemId(), i.getSize().getOptionValue(), i.getQtyInStock() > 0,
                    resolved.containsKey(i.getItemId()) ? resolved.get(i.getItemId()).unitPrice() : i.getSellingPrice(), i.getMrp())).toList();
            CardSize cheapest = sizes.stream().min(Comparator.comparing(CardSize::unitPrice)).orElse(null);
            int maxDiscount = its.stream().mapToInt(i -> resolved.containsKey(i.getItemId()) ? resolved.get(i.getItemId()).discountPercent() : percentOff(i.getMrp(), i.getSellingPrice())).max().orElse(0);
            String[] img = imageByVariant.get(v.getVariantId());
            out.add(new ProductCard(p.getProductId(), p.getProductName(), p.getProductCode(), v.getSuperSku(), v.getColor().getOptionId(), v.getColor().getOptionValue(),
                    v.getColor().getHexCode(), img == null ? null : img[0], img == null ? null : img[1], cheapest == null ? null : cheapest.unitPrice(),
                    cheapest == null ? null : cheapest.mrp(), maxDiscount, sizes.stream().anyMatch(CardSize::inStock), visible, sizes));
        }
        return out;
    }

    // ------------------------------------------------------------------ helpers

    private ItemSnapshot missing(UUID id) {
        return new ItemSnapshot(id, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0, null, null, 0, false, "NOT_FOUND", false, false, null, DEFAULT_POLICY, null);
    }

    private String unavailableReason(ProductItem i, ProductVariant v, Product p, ProductCategory sub) {
        if (i.isDeleted() || v.isDeleted() || p.isDeleted()) {
            return "REMOVED";
        }
        if (!i.isActive() || !v.isActive() || !p.isActive() || !sub.isActive() || !sub.getParentCategory().isActive()
                || sub.isDeleted() || sub.getParentCategory().isDeleted()) {
            return "UNAVAILABLE";
        }
        if (p.getApprovalStatus() != ApprovalStatus.APPROVED) {
            return "UNAVAILABLE";
        }
        return null;
    }

    private Policy policy(ProductPolicy product, ItemPolicy item) {
        boolean returnable = item != null && item.getReturnable() != null ? item.getReturnable() : product != null ? product.isReturnable() : DEFAULT_POLICY.returnable();
        boolean replaceable = item != null && item.getReplaceable() != null ? item.getReplaceable() : product != null ? product.isReplaceable() : DEFAULT_POLICY.replaceable();
        int days = item != null && item.getWindowDays() != null ? item.getWindowDays() : product != null ? product.getWindowDays() : DEFAULT_POLICY.windowDays();
        return new Policy(returnable, replaceable, days);
    }

    private Map<UUID, String[]> primaryImages(Set<UUID> variantIds) {
        Map<UUID, String[]> out = new HashMap<>();
        if (variantIds.isEmpty()) {
            return out;
        }
        for (ProductImage img : images.findPrimaryOf(variantIds)) {
            out.putIfAbsent(img.getVariant().getVariantId(), new String[]{img.getImageUrl(), img.getThumbUrl()});
        }
        return out;
    }

    static int percentOff(BigDecimal mrp, BigDecimal price) {
        if (mrp == null || mrp.signum() <= 0 || price == null) {
            return 0;
        }
        return Math.max(0, mrp.subtract(price).multiply(BigDecimal.valueOf(100)).divide(mrp, 0, java.math.RoundingMode.FLOOR).intValue());
    }
}
