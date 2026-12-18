package com.menzo.Product_Service.product.dto.product.response.admin;

import java.util.UUID;

public record ColorBrief(
        UUID optionId,
        String name,
        String code,
        String hexCode
) {
}
