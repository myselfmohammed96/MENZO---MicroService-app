package com.menzo.Product_Service.product.dto.category;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class CategoryResponses {

    private CategoryResponses() {}

    //  TODO: ParentCategoryResponse is used by sub-category apis as well
    public record ParentCategoryResponse(
            UUID categoryId,
            String name,
            String abbreviation,
            boolean active,
            long subCategoryCount,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
            LocalDateTime createdAt,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
            LocalDateTime updatedAt
    ) {
    }

    public record SubCategoryResponse(
            UUID subCategoryId,
            UUID categoryId,
            String categoryName,
            String name,
            String
            abbreviation,
            boolean active,
            List<VariationBrief> variations,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
            LocalDateTime createdAt,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
            LocalDateTime updatedAt
    ) {
    }

    public record CategoryDetailResponse(
            ParentCategoryResponse category,
            List<SubCategoryResponse> subCategories
    ) {
    }
}
