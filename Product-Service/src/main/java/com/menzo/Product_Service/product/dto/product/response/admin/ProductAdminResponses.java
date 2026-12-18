package com.menzo.Product_Service.product.dto.product.response.admin;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.menzo.Product_Service.product.dto.ImageDtos;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class ProductAdminResponses {

    private ProductAdminResponses() {}

    public record AttributeResponse(
            UUID variationId,
            String variationName,
            UUID optionId,
            String value,
            String code
    ) {
    }

    public record ItemResponse(
            UUID itemId,
            String sku,
            SizeBrief size,
            int qtyInStock,
            BigDecimal sellingPrice,
            BigDecimal mrp,
            BigDecimal minSellingPrice,
            int discountPercent,
            boolean active,
            Long version
    ) {
    }

    public record VariantResponse(
            UUID variantId,
            String superSku,
            ColorBrief color,
            boolean active,
            List<ImageDtos.ImageResponse> images,
            List<ItemResponse> items,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
            LocalDateTime createdAt
    ) {
    }
}
