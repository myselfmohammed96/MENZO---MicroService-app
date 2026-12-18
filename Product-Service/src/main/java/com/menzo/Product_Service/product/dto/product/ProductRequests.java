package com.menzo.Product_Service.product.dto.product;

import com.menzo.Product_Service.product.dto.ImageDtos.ImageRef;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class ProductRequests {

    private ProductRequests() {}

    public record AttributeInput(
            @NotNull(message = "variationId is required.")
            UUID variationId,

            @NotNull(message = "optionId is required.")
            UUID optionId
    ) {
    }

    public record SizeInput(
            @NotNull(message = "Size is required.")
            UUID sizeOptionId,

            @NotNull(message = "Quantity is required.")
            @Min(value = 0, message = "Quantity cannot be negative.")
            @Max(value = 1_000_000, message = "Quantity is too large.")
            Integer qtyInStock,

            @NotNull(message = "Selling price is required.")
            BigDecimal sellingPrice,

            @NotNull(message = "MRP is required.")
            BigDecimal mrp,

            BigDecimal minSellingPrice
    ) {
    }

    /**
     * One colour of the product with its sizes and 3-9 images (staged uploads). superSku is optional: the first free suggestion is used.
     */
    public record VariantInput(
            @NotNull(message = "Colour is required.")
            UUID colorOptionId,

            @Size(max = 24, message = "Super SKU is too long.")
            String superSku,

            @NotEmpty(message = "Add at least one size.")
            @Size(max = 20, message = "Too many sizes.")
            List<@Valid SizeInput> sizes,

            @NotEmpty(message = "Add the colour's images.")
            @Size(max = 9, message = "At most 9 images.")
            List<@Valid ImageRef> images
    ) {
    }

    public record CreateProductRequest(
            @NotNull(message = "Sub-category is required.")
            UUID subCategoryId,

            @NotBlank(message = "Product name is required.")
            @Size(max = 150, message = "Too long.")
            String name,

            @Size(max = 20000, message = "Description is too long.")
            String description,

            @Size(max = 120, message = "Too long.")
            String genericName,

            BigDecimal itemWeight,

            @NotNull(message = "Country of origin is required.")
            UUID countryOfOriginId,

            @NotNull(message = "Manufacturer is required.")
            UUID manufacturerId,

            UUID packerId,

            Boolean podAvailable,

            Boolean freeDelivery,

            Boolean active,

            @Size(max = 30, message = "Too many attributes.")
            List<@Valid AttributeInput> attributes,

            @NotEmpty(message = "Add at least one colour.")
            @Size(max = 30, message = "Too many colours.")
            List<@Valid VariantInput> variants
    ) {
    }

    /**
     * Edit of the step-1 details. Sub-category cannot change (create a new product instead). version: optional optimistic-lock check.
     */
    public record UpdateProductRequest(
            @NotBlank(message = "Product name is required.")
            @Size(max = 150, message = "Too long.")
            String name,

            @Size(max = 20000, message = "Description is too long.")
            String description,

            @Size(max = 120, message = "Too long.")
            String genericName,

            BigDecimal itemWeight,

            @NotNull(message = "Country of origin is required.")
            UUID countryOfOriginId,

            @NotNull(message = "Manufacturer is required.")
            UUID manufacturerId,

            UUID packerId,

            Boolean podAvailable,

            Boolean freeDelivery,

            @Size(max = 30, message = "Too many attributes.")
            List<@Valid AttributeInput> attributes,

            Long version
    ) {
    }

    public record AddSizesRequest(
            @NotEmpty(message = "Add at least one size.")
            @Size(max = 20, message = "Too many sizes.")
            List<@Valid SizeInput> sizes
    ) {
    }

    public record ItemUpdateRequest(
            @NotNull(message = "Quantity is required.")
            @Min(value = 0, message = "Quantity cannot be negative.")
            @Max(value = 1_000_000, message = "Quantity is too large.")
            Integer qtyInStock,

            @NotNull(message = "Selling price is required.")
            BigDecimal sellingPrice,

            @NotNull(message = "MRP is required.")
            BigDecimal mrp,

            BigDecimal minSellingPrice,

            Long version
    ) {
    }

    public record RejectRequest(
            @NotBlank(message = "Please give a reason.")
            @Size(min = 5, max = 500, message = "Reason must be 5-500 characters.")
            String reason
    ) {
    }
}
