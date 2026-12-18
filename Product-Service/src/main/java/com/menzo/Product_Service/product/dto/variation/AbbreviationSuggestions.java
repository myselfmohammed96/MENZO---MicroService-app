package com.menzo.Product_Service.product.dto.variation;

import java.util.List;

public record AbbreviationSuggestions(
        String name,
        List<String> suggestions
) {
}
