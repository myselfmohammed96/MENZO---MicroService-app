package com.menzo.Product_Service.product.dto.category;

import java.util.UUID;

/** Light version for dropdowns / storefront menus. */
public record CategoryOption(
        UUID id,
        String name,
        String abbreviation
) {
}
