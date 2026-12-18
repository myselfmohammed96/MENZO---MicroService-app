package com.menzo.Product_Service.product.service.variation;

import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.common.AbbreviationGenerator;
import com.menzo.Product_Service.product.common.Validators;
import com.menzo.Product_Service.product.dto.variation.AbbreviationSuggestions;
import com.menzo.Product_Service.product.dto.variation.VariationRequests.ColorRequest;
import com.menzo.Product_Service.product.dto.variation.VariationResponses.OptionResponse;
import com.menzo.Product_Service.product.dto.variation.VariationResponses.ColorCreatedResponse;
import com.menzo.Product_Service.product.entity.variation.Variation;
import com.menzo.Product_Service.product.entity.variation.VariationOption;
import com.menzo.Product_Service.repository.product.VariationOptionRepository;
import com.menzo.Product_Service.repository.product.VariationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Color and Size are the system variations:
 * they cannot be edited or deleted, but their options can.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SystemVariationService {

    private final VariationRepository variationRepo;
    private final VariationOptionRepository optionRepo;
    private final VariationUtilProvider util;
    private final VariationServiceGateway gateway;


    /**
     * List color options
     */
    @Transactional(readOnly = true)
    public List<OptionResponse> listColors(String search, Boolean active) {
        Variation color = systemKey(Variation.COLOR);
        return gateway.listOptions(
                color.getVariationId(),
                search,
                active
        );
    }


    /**
     * List size options
     */
    @Transactional(readOnly = true)
    public List<OptionResponse> listSizes(Boolean active) {
        return gateway.listOptions(
                systemKey(Variation.SIZE).getVariationId(),
                null,
                active
        );
    }


    /**
     * Add new color option (on the spot) from the product form
     */
    @Transactional
    public ColorCreatedResponse createColor(ColorRequest request) {
        Variation colorVariation = systemKey(Variation.COLOR);
        VariationOption newColorOption = gateway.newOption(
                colorVariation,
                request.name(),
                request.abbreviation(),
                request.hexCode(),
                request.rgb(),
                true
        );
        List<String> others = AbbreviationGenerator.suggest(
                newColorOption.getOptionValue(),
                4,
                4,
                c -> c.equals(newColorOption.getCode()) || codeTaken(colorVariation, c, OptionService.NONE)
        );
        return new ColorCreatedResponse(util.toOptionResponse(newColorOption, colorVariation), others);
    }


    /**
     * Generate color codes suggestions
     */
    @Transactional(readOnly = true)
    public AbbreviationSuggestions suggestColorCodes(String name) {
        Variation color = systemKey(Variation.COLOR);
        String cleanName = Validators.name(
                "name",
                "Colour name",
                name,
                2,
                40
        );
        return new AbbreviationSuggestions(
                cleanName,
                AbbreviationGenerator.suggest(cleanName, 4, 5, c -> codeTaken(color, c, OptionService.NONE))
        );
    }


    /**
     * provide variation by system key (COLOR or SIZE)
     */
    @Transactional(readOnly = true)
    private Variation systemKey(String key) {
        return variationRepo.findBySystemKey(key)
                .orElseThrow(() -> new CatalogException(ErrorCode.INTERNAL_ERROR, "System variation " + key + " is missing."));
    }


    /**
     * check if option code is already taken:
     * A color code may not equal a size code (and vice versa):
     * both end up side by side in SKUs.
     */
    boolean codeTaken(Variation variation, String code, UUID exclude) {
        //  check for option existence by option code
        if (optionRepo.existsLiveCode(variation.getVariationId(), code, exclude)) {
            return true;
        }
        //  if it is a color variation, check for existence in size options
        if (Variation.COLOR.equals(variation.getSystemKey())) {
            return variationRepo.findBySystemKey(Variation.SIZE)
                    .map(s -> optionRepo.existsLiveCode(s.getVariationId(), code, OptionService.NONE))
                    .orElse(false);
        }
        //  if it is a size variation, check for existence in color options
        if (Variation.SIZE.equals(variation.getSystemKey())) {
            return variationRepo.findBySystemKey(Variation.COLOR)
                    .map(c -> optionRepo.existsLiveCode(c.getVariationId(), code, OptionService.NONE))
                    .orElse(false);
        }
        return false;
    }
}
