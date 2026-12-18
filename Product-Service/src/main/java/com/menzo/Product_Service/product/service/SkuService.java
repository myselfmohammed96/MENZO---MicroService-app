package com.menzo.Product_Service.product.service;

import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.product.common.SkuSuggester;
import com.menzo.Product_Service.product.entity.category.CodeSequence;
import com.menzo.Product_Service.product.entity.category.ProductCategory;
import com.menzo.Product_Service.product.entity.variation.Variation;
import com.menzo.Product_Service.product.entity.variation.VariationOption;
import com.menzo.Product_Service.repository.product.CategoryRepository;
import com.menzo.Product_Service.repository.product.CodeSequenceRepository;
import com.menzo.Product_Service.repository.product.VariantRepository;
import com.menzo.Product_Service.repository.product.VariationOptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Predicate;

/** Short, descriptive super-SKU suggestions: the admin picks one (or types their own) when adding a colour. */
@Service
@RequiredArgsConstructor
public class SkuService {

    private final CategoryRepository categoryRepo;
    private final CodeSequenceRepository sequenceRepo;
    private final VariationOptionRepository optionRepo;
    private final VariantRepository variantRepo;


    /**
     * Provide short super-SKU suggestions (all unused)
     * contains,
     *  - stem (including sub-category)
     *  - color code
     */
    @Transactional(readOnly = true)
    public Suggestions suggest(UUID subCategoryId,
                               String productName,
                               UUID colorOptionId,
                               List<UUID> attributeOptionIds,
                               Integer count) {
        ProductCategory subCategory = categoryRepo.findLiveById(subCategoryId)
                .filter(ProductCategory::isSubCategory)
                .orElseThrow(() -> new CatalogException(ErrorCode.SUB_CATEGORY_NOT_FOUND, "Sub-category not found."));
        VariationOption color = optionRepo.findLiveById(colorOptionId)
                .filter(o -> Variation.COLOR.equals(o.getVariation().getSystemKey()))
                .orElseThrow(() -> CatalogException.invalid("colorId", "Unknown colour."));
        List<VariationOption> attributes = attributeOptionIds == null || attributeOptionIds.isEmpty()
                ? List.of()
                : optionRepo.findLiveByIds(attributeOptionIds);
        long seq = sequenceRepo.findById(subCategoryId)
                .map(CodeSequence::getNextValue)
                .orElse(1L);
        int n = count == null ? 5 : Math.max(1, Math.min(count, 10));
        return new Suggestions(color.getCode(), seq, forProduct(subCategory, productName, color, attributes, seq, n, s -> false));
    }


    /**
     *
     */
    /** Free (unused anywhere, even by deleted variants) suggestions; `alsoTaken` covers the other colours of the same request. */
    public List<String> forProduct(ProductCategory sub,
                                   String productName,
                                   VariationOption color,
                                   List<VariationOption> attrs,
                                   long seq,
                                   int count,
                                   Predicate<String> alsoTaken) {
        List<String> attrCodes = attrs.stream().sorted(Comparator.comparing(o -> o.getVariation().getVariationName())).map(VariationOption::getCode).toList();
        return SkuSuggester.suggest(sub.getParentCategory().getAbbreviation(), sub.getAbbreviation(), productName, attrCodes, seq, color.getCode(), count,
                s -> alsoTaken.test(s) || variantRepo.existsBySuperSku(s));
    }


    //  ----------------------------------------------------------------------  DTO

    public record Suggestions(String colorCode, long nextSequence, List<String> suggestions) {
    }
}
