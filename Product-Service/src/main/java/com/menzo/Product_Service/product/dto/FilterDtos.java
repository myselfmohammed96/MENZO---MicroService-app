package com.menzo.Product_Service.product.dto;


import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Used for product listing filters
 */
public final class FilterDtos {

    private FilterDtos() {
    }

    public record AdminFilter(
            String search,
            UUID categoryId,
            UUID subCategoryId,
            Boolean active,
            String approvalStatus,
            String sort,
            Integer page,
            Integer size
    ) {
    }

    public record PublicFilter(
            String search,
            UUID categoryId,
            UUID subCategoryId,
            List<UUID> colorIds,
            List<UUID> sizeIds,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean inStock,
            String sort,
            Integer page,
            Integer size
    ) {
    }
}
