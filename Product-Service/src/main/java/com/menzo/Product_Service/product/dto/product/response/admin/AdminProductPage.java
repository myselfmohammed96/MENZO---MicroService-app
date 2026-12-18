package com.menzo.Product_Service.product.dto.product.response.admin;

import java.util.List;
import java.util.Map;

public record AdminProductPage(
        List<AdminProductRow> items,
        int page,
        int size,
        long totalItems,
        int totalPages,
        Map<String, Long> statusCounts
) {
}
