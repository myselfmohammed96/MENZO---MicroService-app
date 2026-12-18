package com.menzo.Product_Service.product.dto.variation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class VariationRequests {

    private VariationRequests() {}

    public record VariationRequest(
            @NotBlank(message = "Variation name is required.")
            @Size(max = 60, message = "Too long.")
            String name,

            Boolean active
    ) {
    }

    /** hexCode/rgb: colours only (one of them). code: optional short code used in SKUs, generated if absent. */
    public record OptionRequest(
            @NotBlank(message = "Value is required.")
            @Size(max = 60, message = "Too long.")
            String value,

            @Size(max = 8, message = "Code must be 1-6 characters.")
            String code,

            @Size(max = 20, message = "Invalid colour.")
            String hexCode,

            @Size(max = 30, message = "Invalid colour.")
            String rgb,

            Boolean active
    ) {
    }

    public record ColorRequest(
            @NotBlank(message = "Colour name is required.")
            @Size(max = 60, message = "Too long.")
            String name,

            @Size(max = 20, message = "Invalid colour.")
            String hexCode,

            @Size(max = 30, message = "Invalid colour.")
            String rgb,

            @Size(max = 6, message = "Abbreviation must be 2-4 characters.")
            String abbreviation
    ) {
    }
}
