package com.menzo.Product_Service.product.service;

import java.util.List;
import java.util.UUID;

/** Outcome of a write transaction: which product changed, and image files that become garbage once it has committed. */
public record Written(
        UUID productId,
        List<String[]> filesToDelete
) {
    public static Written of(UUID productId) {
        return new Written(productId, List.of());
    }
}
