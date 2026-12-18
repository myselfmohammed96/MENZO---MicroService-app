package com.menzo.Product_Service.product.service.category;

import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.common.*;
import com.menzo.Product_Service.product.dto.PageData;
import com.menzo.Product_Service.product.dto.category.CategoryOption;
import com.menzo.Product_Service.product.dto.category.CategoryRequests.ParentCategoryRequest;
import com.menzo.Product_Service.product.dto.category.CategoryResponses.ParentCategoryResponse;
import com.menzo.Product_Service.product.dto.category.CategoryResponses.CategoryDetailResponse;
import com.menzo.Product_Service.product.dto.category.CategoryTreeNode;
import com.menzo.Product_Service.product.entity.category.ProductCategory;
import com.menzo.Product_Service.repository.product.CategoryRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepo;
    private final CategoryUtilProvider util;

    @PersistenceContext
    private EntityManager manager;


    //  ------------------------------------------------------------- command methods

    /**
     * Create new parent category
     */
    @Transactional
    public ParentCategoryResponse createParentCategory(UUID adminId, ParentCategoryRequest request) {
        String name = Validators.name(
                "name",
                "Category name",
                request.name(),
                2,
                60
        );
        //  create & save new parent category
        ProductCategory category = new ProductCategory();
        category.setParentScope(CategoryUtilProvider.ROOT);
        util.fillCategory(
                category,
                name,
                request.abbreviation(),
                request.active(),
                adminId,
                CategoryUtilProvider.NONE
        );
        util.saveCategory(category);
        log.info("Category created, id={}", category.getCategoryId());
        return util.toResponse(category, 0);
    }


    /**
     * Update parent category
     */
    @Transactional
    public ParentCategoryResponse updateCategory(UUID parentId, ParentCategoryRequest request) {
        ProductCategory parentCategory = parentCategory(parentId);
        String name = Validators.name(
                "name",
                "Category name",
                request.name(),
                2,
                60
        );
        //  update data
        util.fillCategory(
                parentCategory,
                name,
                request.abbreviation() == null ? parentCategory.getAbbreviation() : request.abbreviation(),
                request.active() == null ? parentCategory.isActive() : request.active(),
                parentCategory.getCreatedBy(),
                parentId
        );
        util.saveCategory(parentCategory);
        return util.toResponse(parentCategory, categoryRepo.countLiveSubs(parentId));
    }


    /**
     * Update parent category status
     */
    @Transactional
    public ParentCategoryResponse setCategoryStatus(UUID parentId, boolean active) {
        ProductCategory parentCategory = parentCategory(parentId);
        parentCategory.setActive(active);
        return util.toResponse(parentCategory, categoryRepo.countLiveSubs(parentId));
    }


    /**
     * Delete parent category (soft)
     */
    @Transactional
    public void deleteCategory(UUID parentId) {
        ProductCategory parentCategory = parentCategory(parentId);
        long subs = categoryRepo.countLiveSubs(parentId);
        if (subs > 0) {
            throw new CatalogException(ErrorCode.HAS_CHILDREN,
                    "This category still has " + subs + " sub-categor" + (subs == 1 ? "y" : "ies") + ". Delete them first.");
        }
        util.softDelete(parentCategory);
    }


    //  ----------------------------------------------------------------- query methods

    /**
     * Provide parent categories listing
     */
    @Transactional(readOnly = true)
    public PageData<ParentCategoryResponse> listCategories(String search,
                                                           Boolean active,
                                                           Integer pageNo,
                                                           Integer sizeNo) {
        int page = PageData.normalizePage(pageNo);
        int size = PageData.normalizeSize(sizeNo, 20, 100);
        //  building predicates
        Jpql query = new Jpql()
                .and("c.parentCategory is null")
                .and("c.deleted = false")
                .and("c.active = :active", "active", active);
        String s = Text.clean(search);
        if (s != null && !s.isEmpty()) {
            query.and("""
                            (LOWER(c.categoryName) LIKE :s escape '\\' 
                            OR LOWER(c.abbreviation) like :s escape '\\') 
                            """,
                    "s",
                    "%" + Text.likeEscape(s.toLowerCase(Locale.ROOT)) + "%");
        }
        //  db access - get categories count & data
        long total = query.apply(manager.createQuery("SELECT COUNT(c) FROM ProductCategory c" + query.where(), Long.class)).getSingleResult();
        List<ProductCategory> categories = query.apply(manager.createQuery("SELECT c FROM ProductCategory c" + query.where() + " ORDER BY c.categoryName", ProductCategory.class))
                .setFirstResult(page * size)
                .setMaxResults(size)
                .getResultList();
        Map<UUID, Long> subCounts = subCounts(categories.stream()
                .map(ProductCategory::getCategoryId)
                .toList()
        );
        return PageData.of(
                categories.stream().map(c -> util.toResponse(c, subCounts.getOrDefault(c.getCategoryId(), 0L))).toList(),
                page,
                size,
                total
        );
    }


    /**
     * Provide parent category details (with its sub-categories details)
     */
    @Transactional(readOnly = true)
    public CategoryDetailResponse categoryDetails(UUID parentId) {
        ProductCategory parentCategory = parentCategory(parentId);
        List<ProductCategory> subs = manager.createQuery("""
                        SELECT s FROM ProductCategory s 
                        JOIN FETCH s.parentCategory 
                            WHERE s.parentCategory.categoryId = :id 
                                AND s.deleted = FALSE 
                            ORDER BY s.categoryName
                        """, ProductCategory.class)
                .setParameter("id", parentId)
                .getResultList();
        return new CategoryDetailResponse(
                util.toResponse(parentCategory, subs.size()),
                subs.stream().map(util::toSubResponse).toList()
        );
    }


    /**
     * Provides active parent categories + their active sub-categories
     * (for Storefront menu)
     */
    @Transactional(readOnly = true)
    public List<CategoryTreeNode> categoryPublicTree() {
        List<ProductCategory> roots = categoryRepo.findActiveRoots();
        if (roots.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<CategoryOption>> subs = categoryRepo.findActiveSubsOf(roots.stream()
                        .map(ProductCategory::getCategoryId)
                        .toList()).stream()
                .collect(Collectors.groupingBy(
                        s -> s.getParentCategory().getCategoryId(),
                        LinkedHashMap::new,
                        Collectors.mapping(
                                s -> new CategoryOption(s.getCategoryId(), s.getCategoryName(), s.getAbbreviation()),
                                Collectors.toList()
                        )));
        return roots.stream()
                .map(r -> new CategoryTreeNode(
                        r.getCategoryId(),
                        r.getCategoryName(),
                        subs.getOrDefault(r.getCategoryId(), List.of())
                )).toList();
    }


    /**
     * Provide all parent categories (live & active)
     * (for dropdowns)
     */
    @Transactional(readOnly = true)
    public List<CategoryOption> activeCategories() {
        return categoryRepo.findActiveRoots().stream()
                .map(c -> new CategoryOption(
                        c.getCategoryId(),
                        c.getCategoryName(),
                        c.getAbbreviation()
                )).toList();
    }


    /**
     * provide parent category by category ID
     */
    ProductCategory parentCategory(UUID parentId) {
        ProductCategory category = categoryRepo.findLiveById(parentId)
                .orElseThrow(() -> new CatalogException(ErrorCode.CATEGORY_NOT_FOUND, "Category not found."));
        //  throw if it is sub-category
        if (category.isSubCategory()) {
            throw new CatalogException(ErrorCode.CATEGORY_NOT_FOUND, "Category not found.");
        }
        return category;
    }


    //  ---------------------------------------------------------------- helpers

    /**
     * provide sub-category count for every given parent category ID
     */
    private Map<UUID, Long> subCounts(List<UUID> parentIds) {
        if (parentIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Long> m = new HashMap<>();
        for (Object[] row : categoryRepo.countSubsFor(parentIds)) {
            m.put((UUID) row[0], (Long) row[1]);
        }
        return m;
    }
}
