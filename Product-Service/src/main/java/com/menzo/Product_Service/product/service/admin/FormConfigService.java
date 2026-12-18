package com.menzo.Product_Service.product.service.admin;

import com.menzo.Product_Service.product.dto.variation.AttributeField;
import com.menzo.Product_Service.product.dto.variation.VariationResponses.FormConfigResponse;
import com.menzo.Product_Service.product.entity.category.ProductCategory;
import com.menzo.Product_Service.product.entity.variation.Variation;
import com.menzo.Product_Service.product.service.category.SubCategoryService;
import com.menzo.Product_Service.product.service.variation.OptionService;
import com.menzo.Product_Service.product.service.variation.SystemVariationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FormConfigService {

    private final SubCategoryService subCatService;
    private final OptionService optService;
    private final SystemVariationService systemVariationService;


    /**
     * Provides variation details of sub-category
     */
    @Transactional(readOnly = true)
    public FormConfigResponse variationsForSubCategory(UUID subId) {
        //  fetch sub-category
        ProductCategory sub = subCatService.provideSubCategory(subId);
        //  get variations of sub-category
        List<AttributeField> fields = sub.getVariations().stream()
                .filter(v -> !v.isDeleted() && v.isActive())
                .sorted(Comparator.comparing(Variation::getVariationName))
                .map(v -> new AttributeField(v.getVariationId(), v.getVariationName(), optService.listOptions(v.getVariationId(), null, true)))
                .toList();
        return new FormConfigResponse(
                sub.getCategoryId(),
                sub.getCategoryName(),
                sub.getParentCategory().getCategoryName(),
                sub.getAbbreviation(),
                sub.getParentCategory().getAbbreviation(),
                fields,
                systemVariationService.listSizes(true),
                systemVariationService.listColors(null, true)
        );
    }
}
