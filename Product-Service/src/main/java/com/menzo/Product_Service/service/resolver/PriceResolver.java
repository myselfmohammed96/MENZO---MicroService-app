package com.menzo.Product_Service.service.resolver;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Single place that turns "list price" into "price the customer pays". Implemented by the discount engine. */
public interface PriceResolver {

    record Input(UUID itemId, UUID productId, UUID variantId, UUID colorOptionId, UUID sizeOptionId, UUID subCategoryId, UUID categoryId,
                 BigDecimal mrp, BigDecimal listPrice, BigDecimal minSellingPrice) {
    }

    /** unitPrice never goes below the item's floor and never above its list price. discountPercent is against MRP. */
    record Resolved(BigDecimal unitPrice, int discountPercent, String label, UUID discountId) {
    }

    Map<UUID, Resolved> resolve(Collection<Input> inputs);
}
