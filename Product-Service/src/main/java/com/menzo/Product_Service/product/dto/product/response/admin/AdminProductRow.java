package com.menzo.Product_Service.product.dto.product.response.admin;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record AdminProductRow(
        UUID productId,
        String productName,
        String productCode,
        String categoryName,
        String subCategoryName,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Integer minStockQty,
        Integer maxStockQty,
        long totalStock,
        long colorCount,
        String activeStatus,
        String approvalStatus,
        String iconImage,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
        LocalDateTime latestCreatedAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
        LocalDateTime oldestCreatedAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
        LocalDateTime createdAt
) {
}
