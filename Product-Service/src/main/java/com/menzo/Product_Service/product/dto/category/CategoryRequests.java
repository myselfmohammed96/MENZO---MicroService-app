package com.menzo.Product_Service.product.dto.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public final class CategoryRequests {

    private CategoryRequests() {
    }

    public record ParentCategoryRequest(
            @NotBlank(message = "Category name is required.")
            @Size(max = 100, message = "Too long.")
            String name,

            @Size(max = 6, message = "Abbreviation must be 2-6 characters.")
            String abbreviation,

            Boolean active
    ) {
    }


    /**
     * variationIds = the EXTRA variations (collar type, sleeve length...). Colour and size always apply and are added for you.
     */
    public record SubCategoryRequest(
            @NotNull(message = "Parent category is required.")
            UUID parentCategoryId,

            @NotBlank(message = "Sub-category name is required.")
            @Size(max = 100, message = "Too long.")
            String name,

            @Size(max = 6, message = "Abbreviation must be 2-6 characters.")
            String abbreviation,

            @Size(max = 20, message = "Too many variations.")
            List<UUID> variationIds,

            Boolean active
    ) {
    }

    public record StatusRequest(
            @NotNull(message = "active is required.")
            Boolean active
    ) {
    }
}
