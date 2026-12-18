package com.menzo.Product_Service.product.dto.product.response.customer;

import com.menzo.Product_Service.product.dto.product.response.admin.CompanyBrief;
import com.menzo.Product_Service.product.dto.product.response.admin.Named;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class ProductCustomerResponses {

    private ProductCustomerResponses() {
    }

    public record PublicSize(
            UUID itemId,
            String sku,
            UUID sizeOptionId,
            String size,
            BigDecimal sellingPrice,
            BigDecimal mrp,
            int discountPercent,
            boolean inStock,
            Integer stockLeft
    ) {
    }

    public record PublicImage(
            String url,
            String thumbUrl,
            int order,
            boolean primary
    ) {
    }

    public record PublicVariant(
            String superSku,
            UUID colorOptionId,
            String color,
            String hexCode,
            List<PublicImage> images,
            List<PublicSize> sizes,
            BigDecimal minPrice,
            boolean inStock
    ) {
    }

    public record PublicAttribute(
            String name,
            String value
    ) {
    }

    public record PublicProductDetail(
            UUID productId,
            String productCode,
            String name,
            String description,
            String genericName,
            BigDecimal itemWeight,
            Named category,
            Named subCategory,
            List<PublicAttribute> attributes,
            String countryOfOrigin,
            CompanyBrief manufacturer,
            CompanyBrief packer,
            boolean podAvailable,
            boolean freeDelivery,
            String defaultSuperSku,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            boolean inStock,
            List<PublicVariant> variants
    ) {
    }

    /**
     * swatch -> sample cut strip of material
     */
    public record Swatch(
            UUID colorOptionId,
            String color,
            String hexCode,
            String superSku,
            String thumbUrl
    ) {
    }

    public record PublicProductRow(
            UUID productId,
            String productName,
            String productCode,
            String subCategoryName,
            String categoryName,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            int maxDiscountPercent,
            boolean inStock,
            Integer stockLeft,
            String iconImage,
            String defaultSuperSku,
            List<Swatch> colors
    ) {
    }

    public record PublicProductPage(
            List<PublicProductRow> items,
            int page,
            int size,
            long totalItems,
            int totalPages
    ) {
    }

    public record FilterOption(
            UUID id,
            String name,
            String hexCode
    ) {
    }

    public record ProductFilters(
            List<FilterOption> colors,
            List<FilterOption> sizes,
            BigDecimal minPrice,
            BigDecimal maxPrice
    ) {
    }
}
