package com.menzo.Product_Service.product.dto.product.response.admin;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record AdminProductDetail(
        UUID productId,
        String productCode,
        String name,
        String description,
        String genericName,
        BigDecimal itemWeight,
        Named category,
        Named subCategory,
        Named countryOfOrigin,
        CompanyBrief manufacturer,
        CompanyBrief packer,
        boolean podAvailable,
        boolean freeDelivery,
        boolean active,
        String approvalStatus,
        String rejectionReason,
        UUID submittedBy,
        UUID reviewedBy,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
        LocalDateTime reviewedAt,
        List<ProductAdminResponses.AttributeResponse> attributes,
        List<ProductAdminResponses.VariantResponse> variants,
        Readiness readiness,
        Long version,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
        LocalDateTime createdAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
        LocalDateTime updatedAt
) {
}
