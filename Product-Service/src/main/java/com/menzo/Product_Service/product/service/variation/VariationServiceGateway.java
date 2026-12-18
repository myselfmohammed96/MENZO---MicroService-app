package com.menzo.Product_Service.product.service.variation;

import com.menzo.Product_Service.product.dto.variation.VariationResponses.OptionResponse;
import com.menzo.Product_Service.product.entity.variation.Variation;
import com.menzo.Product_Service.product.entity.variation.VariationOption;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class VariationServiceGateway {

    private final VariationService vService;
    private final OptionService optService;


    /**
     * Provide access to variation() method in VariationService
     */
    Variation variation(UUID vId) {
        return vService.variation(vId);
    }


    /**
     * Provide access to listOptions() method in OptionService
     */
    List<OptionResponse> listOptions(UUID vId, String search, Boolean active) {
        return optService.listOptions(vId, search, active);
    }


    /**
     * Provide access to newOption() method in OptionService
     */
    VariationOption newOption(Variation variation,
                              String valueRaw,
                              String codeRaw,
                              String hexRaw,
                              String rgbRaw,
                              boolean active) {
        return optService.newOption(
                variation,
                valueRaw,
                codeRaw,
                hexRaw,
                rgbRaw,
                active
        );
    }
}
