package com.menzo.Product_Service.product.dto.product.response.admin;

import java.util.UUID;

public record SizeBrief(
        UUID optionId,
        String value,
        String code
) {
}
