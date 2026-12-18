package com.menzo.Product_Service.product.service.category;

import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.common.Jpql;
import com.menzo.Product_Service.product.common.Text;
import com.menzo.Product_Service.product.common.Validators;
import com.menzo.Product_Service.product.dto.PageData;
import com.menzo.Product_Service.product.dto.category.CategoryOption;
import com.menzo.Product_Service.product.dto.category.CategoryRequests.SubCategoryRequest;
import com.menzo.Product_Service.product.dto.category.CategoryResponses.SubCategoryResponse;
import com.menzo.Product_Service.product.entity.category.CodeSequence;
import com.menzo.Product_Service.product.entity.category.ProductCategory;
import com.menzo.Product_Service.product.entity.variation.Variation;
import com.menzo.Product_Service.repository.product.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubCategoryService {

    private final CategoryUtilProvider util;
    private final CategoryService catService;

    private final CategoryRepository categoryRepo;
    private final ProductRepository productRepo;
    private final VariationRepository variationRepo;
    private final AttributeRepository attributeRepo;
    private final CodeSequenceRepository sequenceRepo;

    @PersistenceContext
    private EntityManager manager;


    //  ----------------------------------------------------------- command methods

    /**
     * Create new sub-category
     */
    @Transactional
    public SubCategoryResponse createSubCategory(UUID adminId, SubCategoryRequest request) {
        ProductCategory parent = catService.parentCategory(request.parentCategoryId());
        String name = Validators.name(
                "name",
                "Sub-category name",
                request.name(),
                2,
                60
        );
        //  create & save new sub-category
        ProductCategory subCategory = new ProductCategory();
        subCategory.setParentCategory(parent);
        subCategory.setParentScope(parent.getCategoryId().toString());
        util.fillCategory(
                subCategory,
                name,
                request.abbreviation(),
                request.active(),
                adminId,
                CategoryUtilProvider.NONE
        );
        //  resolve & set variations
        subCategory.setVariations(resolveVariations(request.variationIds()));
        util.saveCategory(subCategory);

        CodeSequence seq = new CodeSequence();
        seq.setSubCategoryId(subCategory.getCategoryId());                 // created together with the sub-category: no insert race when products are added
        sequenceRepo.save(seq);
        log.info("Sub-category created, id={}", subCategory.getCategoryId());
        return util.toSubResponse(subCategory);
    }


    /**
     * Update sub-category
     */
    @Transactional
    public SubCategoryResponse updateSubCategory(UUID subId, SubCategoryRequest request) {
        ProductCategory subCategory = subCategory(subId);
        if (!subCategory.getParentCategory().getCategoryId().equals(request.parentCategoryId())) {
            throw CatalogException.invalid("parentCategoryId", "A sub-category cannot be moved to another category.");
        }
        String name = Validators.name(
                "name",
                "Sub-category name",
                request.name(),
                2,
                60
        );
        //  resolve & update variations
        Set<Variation> wanted = resolveVariations(request.variationIds());
        for (Variation removed : subCategory.getVariations()) {
            if (!wanted.contains(removed) && attributeRepo.countLiveUsingVariationInSubCategory(removed.getVariationId(), subId) > 0) {
                throw new CatalogException(ErrorCode.IN_USE,
                        "'" + removed.getVariationName() + "' is used by products in this sub-category, so it cannot be removed.");
            }
        }
        //  update data
        util.fillCategory(
                subCategory,
                name,
                request.abbreviation() == null ? subCategory.getAbbreviation() : request.abbreviation(),
                request.active() == null ? subCategory.isActive() : request.active(),
                subCategory.getCreatedBy(),
                subId
        );
        subCategory.getVariations().clear();
        subCategory.getVariations().addAll(wanted);
        util.saveCategory(subCategory);
        return util.toSubResponse(subCategory);
    }


    /**
     * Update sub-category status
     */
    @Transactional
    public SubCategoryResponse setSubCategoryStatus(UUID subId, boolean active) {
        ProductCategory sub = subCategory(subId);
        sub.setActive(active);
        return util.toSubResponse(sub);
    }


    /**
     * Delete sub-category (soft)
     */
    @Transactional
    public void deleteSubCategory(UUID subId) {
        ProductCategory sub = subCategory(subId);
        long used = productRepo.countLiveBySubCategory(subId);
        if (used > 0) {
            throw new CatalogException(ErrorCode.IN_USE,
                    "This sub-category has " + used + " product" + (used == 1 ? "" : "s") + ". Move or delete them first.");
        }
        util.softDelete(sub);
    }


    //  --------------------------------------------------------------------- query methods

    /**
     * Provide sub-categories listing
     */
    @Transactional(readOnly = true)
    public PageData<SubCategoryResponse> listSubCategories(UUID parentId,
                                                           String search,
                                                           Boolean active,
                                                           Integer pageNo,
                                                           Integer sizeNo) {
        int page = PageData.normalizePage(pageNo);
        int size = PageData.normalizeSize(sizeNo, 20, 100);
        //  building predicates
        Jpql query = new Jpql()
                .and("c.deleted = false")
                .and("p.deleted = false")
                .and("p.parentCategoryId = :cid", "cid", parentId)
                .and("c.active = :active", "active", active);
        String s = Text.clean(search);
        if (s != null && !s.isEmpty()) {
            query.and("""
                            (LOWER(c.categoryName) LIKE :s escape '\\' 
                            OR LOWER(c.abbreviation) LIKE :s escape '\\')
                            """,
                    "s",
                    "%" + Text.likeEscape(s.toLowerCase(Locale.ROOT)) + "%");
        }
        //  db access - get sub-categories count & data
        long total = query.apply(manager.createQuery("SELECT COUNT(c) FROM ProductCategory c JOIN c.parentCategory p" + query.where(), Long.class)).getSingleResult();
        List<ProductCategory> subs = query.apply(manager.createQuery("SELECT c FROM ProductCategory c JOIN FETCH c.parentCategory p" + query.where() + " ORDER BY p.categoryName, c.categoryName", ProductCategory.class))
                .setFirstResult(page * size)
                .setMaxResults(size)
                .getResultList();
        return PageData.of(
                subs.stream().map(util::toSubResponse).toList(),
                page,
                size,
                total
        );
    }


    /**
     * Provide sub-category details
     */
    @Transactional(readOnly = true)
    public SubCategoryResponse subCategoryDetails(UUID subId) {
        return util.toSubResponse(subCategory(subId));
    }


    /**
     * Provide live sub-category.
     */
    @Transactional(readOnly = true)
    public ProductCategory provideSubCategory(UUID subId) {
        return subCategory(subId);
    }


    /**
     * provide active sub-categories of a parent:
     * (used for sub-category select)
     */
    @Transactional(readOnly = true)
    public List<CategoryOption> activeSubCategories(UUID parentId) {
        catService.parentCategory(parentId);
        return categoryRepo.findActiveSubs(parentId).stream()
                .map(c -> new CategoryOption(c.getCategoryId(), c.getCategoryName(), c.getAbbreviation())).toList();
    }


    //  ---------------------------------------------------------------------- helper

    /**
     * provide sub-category by category ID
     */
    //  TODO: revise this method -> make difference between parent and sub in findLiveById()
    private ProductCategory subCategory(UUID id) {
        ProductCategory category = categoryRepo.findLiveById(id)
                .orElseThrow(() -> new CatalogException(ErrorCode.SUB_CATEGORY_NOT_FOUND, "Sub-category not found."));
        if (!category.isSubCategory()) {
            throw new CatalogException(ErrorCode.SUB_CATEGORY_NOT_FOUND, "Sub-category not found.");
        }
        return category;
    }


    //  ---------------------------------------------------------------------- variation set
    /**
     * Resolve unique variations by variation IDs
     */
    private Set<Variation> resolveVariations(List<UUID> ids) {
        Set<UUID> unique = ids == null ? Set.of() : new LinkedHashSet<>(ids);
        if (unique.isEmpty()) {
            return new HashSet<>();
        }
        List<Variation> found = variationRepo.findLiveByIds(unique);
        if (found.size() != unique.size()) {
            throw CatalogException.invalid("variationIds", "One or more variations do not exist.");
        }
        for (Variation v : found) {
            if (v.isSystem()) {
                throw CatalogException.invalid("variationIds", "Colour and size apply to every product automatically; do not add them.");
            }
            if (!v.isActive()) {
                throw CatalogException.invalid("variationIds", "'" + v.getVariationName() + "' is inactive.");
            }
        }
        return new HashSet<>(found);
    }
}
