package com.menzo.Product_Service.product.service.category;

import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.common.AbbreviationGenerator;
import com.menzo.Product_Service.product.common.Text;
import com.menzo.Product_Service.product.common.Validators;
import com.menzo.Product_Service.product.dto.category.CategoryResponses.ParentCategoryResponse;
import com.menzo.Product_Service.product.dto.category.CategoryResponses.SubCategoryResponse;
import com.menzo.Product_Service.product.dto.category.VariationBrief;
import com.menzo.Product_Service.product.entity.category.ProductCategory;
import com.menzo.Product_Service.product.entity.variation.Variation;
import com.menzo.Product_Service.repository.product.CategoryRepository;
import com.menzo.Product_Service.repository.product.VariationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryUtilProvider {

    static final UUID NONE = new UUID(0L, 0L);
    static final String ROOT = "ROOT";

    private final VariationRepository variationRepo;
    private final CategoryRepository categoryRepo;


    /**
     * generate parent category response
     */
    ParentCategoryResponse toResponse(ProductCategory category, long subCount) {
        return new ParentCategoryResponse(
                category.getCategoryId(),
                category.getCategoryName(),
                category.getAbbreviation(),
                category.isActive(),
                subCount,
                category.getCreatedAt(),
                category.getUpdatedAt()
        );
        //  TODO: ParentCategoryResponse is used by sub-category apis as well
    }


    /**
     * generate sub-category response
     */
    SubCategoryResponse toSubResponse(ProductCategory subCategory) {
        List<VariationBrief> list = new ArrayList<>();

        //  color & size variations
        variationRepo.findBySystemKey(Variation.COLOR)
                .ifPresent(v -> list.add(new VariationBrief(
                        v.getVariationId(),
                        v.getVariationName(),
                        true,
                        true
                )));
        variationRepo.findBySystemKey(Variation.SIZE)
                .ifPresent(v -> list.add(new VariationBrief(
                        v.getVariationId(),
                        v.getVariationName(),
                        true,
                        true
                )));

        //  other variations
        subCategory.getVariations().stream()
                .filter(v -> !v.isDeleted())
                .sorted(Comparator.comparing(Variation::getVariationName))
                .forEach(v -> list.add(new VariationBrief(
                        v.getVariationId(),
                        v.getVariationName(),
                        false,
                        false
                )));

        ProductCategory parent = subCategory.getParentCategory();
        return new SubCategoryResponse(
                subCategory.getCategoryId(),
                parent.getCategoryId(),
                parent.getCategoryName(),
                subCategory.getCategoryName(),
                subCategory.getAbbreviation(),
                subCategory.isActive(),
                list,
                subCategory.getCreatedAt(),
                subCategory.getUpdatedAt()
        );
    }


    /**
     * fill category (parent & sub)
     */
    void fillCategory(ProductCategory category,
                              String name,
                              String abbreviationInput,
                              Boolean active,
                              UUID createdBy,
                              UUID selfId) {
        String nameKey = Text.normalizeKey(name);
        //  duplicate category check
        if (categoryRepo.existsLiveName(category.getParentScope(), nameKey, selfId)) {
            throw new CatalogException(ErrorCode.DUPLICATE_NAME, "'" + name + "' already exists" + (ROOT.equals(category.getParentScope()) ? "." : " in this category."));
        }
        //  abbreviation
        String abbr = Validators.abbreviation("abbreviation", abbreviationInput);
        if (abbr == null) {
            List<String> free = AbbreviationGenerator.suggest(
                    name,
                    5,
                    1,
                    abb -> categoryRepo.existsLiveAbbreviation(abb, selfId)
            );
            abbr = free.get(0);
        } else if (categoryRepo.existsLiveAbbreviation(abbr, selfId)) {
            throw new CatalogException(ErrorCode.DUPLICATE_ABBREVIATION, "Abbreviation '" + abbr + "' is already used.");
        }
        //  fill category object
        category.setCategoryName(name);
        category.setNameKey(nameKey);
        category.setAbbreviation(abbr);
        category.setActive(active == null || active);
        if (category.getCreatedBy() == null) {
            category.setCreatedBy(createdBy);
        }
    }


    /**
     * save category (parent & sub)
     */
    void saveCategory(ProductCategory category) {
        try {
            categoryRepo.saveAndFlush(category);
        } catch (DataIntegrityViolationException ex) {                 // two admins saving the same name at once
            throw new CatalogException(ErrorCode.DUPLICATE_NAME, "That name or abbreviation was just taken. Please try another.", ex);
        }
    }


    /**
     * delete category (soft) (parent & sub)
     */
    void softDelete(ProductCategory category) {
        category.setDeleted(true);
        category.setActive(false);
        category.setDeletedAt(LocalDateTime.now());
        category.setDeleteToken(Text.newDeleteToken());
        categoryRepo.save(category);
        log.info("Category soft-deleted, id={}", category.getCategoryId());
    }
}
