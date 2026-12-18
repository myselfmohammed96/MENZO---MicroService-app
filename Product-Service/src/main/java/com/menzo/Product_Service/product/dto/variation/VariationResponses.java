package com.menzo.Product_Service.product.dto.variation;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class VariationResponses {

    private VariationResponses() {}


    public record OptionResponse(
            UUID optionId,
            UUID variationId,
            String variationName,
            String value,
            String code,
            String hexCode,
            boolean active,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
            LocalDateTime createdAt
    ) {
    }


    public record VariationResponse(
            UUID variationId,
            String name,
            boolean system,
            String systemKey,
            boolean active,
            long optionCount,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
            LocalDateTime createdAt,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
            LocalDateTime updatedAt
    ) {
    }


    public record VariationDetailResponse(
            VariationResponse variation,
            List<OptionResponse> options
    ) {
    }


    /**
     * Response for "add color on the spot":
     * the created color + other free abbreviations the admin could have used.
     */
    public record ColorCreatedResponse(
            OptionResponse color,
            List<String> otherAbbreviations
    ) {
    }


    /** Everything the add-product form needs for one sub-category in a single call. */
    public record FormConfigResponse(
            UUID subCategoryId,
            String subCategoryName,
            String categoryName,
            String subCategoryAbbreviation,
            String categoryAbbreviation,
            List<AttributeField> attributes,
            List<OptionResponse> sizes,
            List<OptionResponse> colors
    ) {
    }
}
