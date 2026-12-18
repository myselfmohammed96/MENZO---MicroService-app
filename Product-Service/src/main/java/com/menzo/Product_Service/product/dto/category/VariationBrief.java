package com.menzo.Product_Service.product.dto.category;

import java.util.UUID;

public record VariationBrief(
        UUID variationId,
        String name,
        boolean mandatory,
        boolean system
) {
}
