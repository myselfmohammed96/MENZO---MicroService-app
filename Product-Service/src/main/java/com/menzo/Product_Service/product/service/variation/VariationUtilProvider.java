package com.menzo.Product_Service.product.service.variation;

import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.dto.variation.VariationResponses.VariationResponse;
import com.menzo.Product_Service.product.dto.variation.VariationResponses.OptionResponse;
import com.menzo.Product_Service.product.entity.variation.Variation;
import com.menzo.Product_Service.product.entity.variation.VariationOption;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class VariationUtilProvider {

    private final VariationServiceGateway gateway;


    /**
     * build variation response
     */
    VariationResponse toVariationResponse(Variation v, long optionCount) {
        return new VariationResponse(
                v.getVariationId(),
                v.getVariationName(),
                v.isSystem(),
                v.getSystemKey(),
                v.isActive(),
                optionCount,
                v.getCreatedAt(),
                v.getUpdatedAt()
        );
    }


    /**
     * build option response
     */
    OptionResponse toOptionResponse(VariationOption o, Variation v) {
        return new OptionResponse(
                o.getOptionId(),
                v.getVariationId(),
                v.getVariationName(),
                o.getOptionValue(),
                o.getCode(),
                o.getHexCode(),
                o.isActive(),
                o.getCreatedAt()
        );
    }


    /**
     * ensure and return editable variation (throw if not editable)
     *   System variations (COLOR & SIZE) -> not editable
     *   Non-system variations -> editable
     */
    Variation isEditable(UUID vId) {
        Variation variation = gateway.variation(vId);
        if (variation.isSystem()) {
            throw new CatalogException(ErrorCode.SYSTEM_PROTECTED, "'" + variation.getVariationName() + "' is a default variation and cannot be changed or deleted. You can manage its options.");
        }
        return variation;
    }


    /**
     * Get variation by variation ID
     * Provide access to variation() method in VariationService
     */
    Variation variation(UUID vId) {
        return gateway.variation(vId);
    }
}
