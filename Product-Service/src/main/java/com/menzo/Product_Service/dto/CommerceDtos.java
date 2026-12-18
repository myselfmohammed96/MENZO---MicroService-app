package com.menzo.Product_Service.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class CommerceDtos {

    private CommerceDtos() {
    }

    public record ItemLookupRequest(
            @NotEmpty(message = "itemIds is required.")
            @Size(max = 100, message = "At most 100 items.")
            List<UUID> itemIds
    ) {
    }

    public record CardKey(
            @NotNull
            UUID productId,
            @NotNull
            String superSku
    ) {
    }

    public record CardLookupRequest(
            @NotEmpty(message = "entries is required.")
            @Size(max = 100, message = "At most 100 entries.")
            List<CardKey> entries
    ) {
    }

    /** What happens after delivery: effective return / replacement rules for this item (item override, else product, else defaults). */
    public record Policy(
            boolean returnable,
            boolean replaceable,
            int windowDays
    ) {
    }

    /**
     * Everything another service needs to put an item in a cart or an order. unitPrice is what the customer pays now (after discounts);
     * listPrice is the catalog selling price before discounts. purchasable=false comes with a reason the UI can show.
     */
    public record ItemSnapshot(
            UUID itemId,
            UUID productId,
            String productCode,
            String productName,
            String superSku,
            String sku,
            UUID categoryId,
            UUID subCategoryId,
            String categoryName,
            String subCategoryName,
            UUID colorOptionId,
            String colorName,
            String hexCode,
            UUID sizeOptionId,
            String sizeName,
            String imageUrl,
            String thumbUrl,
            BigDecimal mrp,
            BigDecimal listPrice,
            BigDecimal unitPrice,
            int discountPercent,
            String discountLabel,
            UUID discountId,
            int qtyInStock,
            boolean purchasable,
            String unavailableReason,
            boolean freeDelivery,
            boolean podAvailable,
            BigDecimal weightGrams,
            Policy policy,
            Long itemVersion
    ) {
    }

    public record CardSize(
            UUID itemId,
            String size,
            boolean inStock,
            BigDecimal unitPrice,
            BigDecimal mrp
    ) {
    }

    /** A product in one colour, for wishlists and sharing. */
    public record ProductCard(
            UUID productId,
            String productName,
            String productCode,
            String superSku,
            UUID colorOptionId,
            String colorName,
            String hexCode,
            String imageUrl,
            String thumbUrl,
            BigDecimal minPrice,
            BigDecimal mrpOfMin,
            int maxDiscountPercent,
            boolean inStock,
            boolean visible,
            List<CardSize> sizes
    ) {
    }
}
