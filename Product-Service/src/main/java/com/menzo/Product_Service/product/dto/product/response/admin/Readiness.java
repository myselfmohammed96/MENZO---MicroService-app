package com.menzo.Product_Service.product.dto.product.response.admin;

import java.util.List;

public record Readiness(
        boolean ready,
        List<String> issues
) {
}
