package com.menzo.Product_Service.product.dto.variation;

import com.menzo.Product_Service.product.dto.variation.VariationResponses.OptionResponse;

import java.util.List;
import java.util.UUID;

public record AttributeField(
        UUID variationId,
        String name,
        List<OptionResponse> options
) {
}
