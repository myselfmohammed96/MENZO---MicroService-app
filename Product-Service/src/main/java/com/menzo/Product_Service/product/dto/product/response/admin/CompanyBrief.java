package com.menzo.Product_Service.product.dto.product.response.admin;

import java.util.UUID;

public record CompanyBrief(
        UUID companyId,
        String name,
        String address
) {
}
