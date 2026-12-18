package com.menzo.Product_Service.product.dto.category;

import java.util.List;
import java.util.UUID;

public record CategoryTreeNode(
        UUID categoryId,
        String name,
        List<CategoryOption> subCategories
) {
}
