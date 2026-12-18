package com.menzo.Product_Service.controller.product.admin;

import com.menzo.Product_Service.global.dto.ApiResponse;
import com.menzo.Product_Service.product.common.AdminIdResolver;
import com.menzo.Product_Service.product.dto.PageData;
import com.menzo.Product_Service.product.dto.category.CategoryOption;
import com.menzo.Product_Service.product.dto.category.CategoryRequests.ParentCategoryRequest;
import com.menzo.Product_Service.product.dto.category.CategoryRequests.SubCategoryRequest;
import com.menzo.Product_Service.product.dto.category.CategoryRequests.StatusRequest;
import com.menzo.Product_Service.product.dto.category.CategoryResponses.SubCategoryResponse;
import com.menzo.Product_Service.product.dto.category.CategoryResponses.CategoryDetailResponse;
import com.menzo.Product_Service.product.dto.category.CategoryResponses.ParentCategoryResponse;
import com.menzo.Product_Service.product.dto.variation.VariationResponses.FormConfigResponse;
import com.menzo.Product_Service.product.service.admin.FormConfigService;
import com.menzo.Product_Service.product.service.category.CategoryService;
import com.menzo.Product_Service.product.service.category.SubCategoryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static com.menzo.Product_Service.product.dto.Api.created;
import static com.menzo.Product_Service.product.dto.Api.ok;

@RestController
@RequestMapping("/internal/v1/resolver/catalog")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService catService;
    private final SubCategoryService subCatService;
    private final FormConfigService formConfig;
    private final AdminIdResolver adminResolver;


    //  ----------------------------------------------------------------- parent categories

    /**
     * Create new parent category
     */
    @PostMapping(
            value = "/categories",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<ApiResponse<ParentCategoryResponse>> createParentCategory(@Valid @RequestBody ParentCategoryRequest request,
                                                                                    HttpServletRequest http) {
        UUID adminId = adminResolver.resolve(http);
        ParentCategoryResponse result = catService.createParentCategory(adminId, request);
        return created("Category added.", result);
    }


    /**
     * Update parent category
     */
    @PutMapping("/categoryService/{id}")
    public ResponseEntity<?> updateCategory(@PathVariable UUID id,
                                            @Valid @RequestBody ParentCategoryRequest request) {
        ParentCategoryResponse data = catService.updateCategory(id, request);
        return ok("Category updated.", data);
    }


    /**
     * Update parent category status
     */
    @PatchMapping("/categoryService/{id}/status")
    public ResponseEntity<?> categoryStatus(@PathVariable UUID id,
                                            @Valid @RequestBody StatusRequest request) {
        ParentCategoryResponse data = catService.setCategoryStatus(id, request.active());
        return ok(request.active() ? "Category activated." : "Category deactivated.", data);
    }


    /**
     * Delete parent category (soft)
     */
    @DeleteMapping("/categoryService/{id}")
    public ResponseEntity<?> deleteCategory(@PathVariable UUID id) {
        catService.deleteCategory(id);
        return ok("Category deleted.", null);
    }


    /**
     * Get parent categories listing
     */
    @GetMapping("/categories")
    public ResponseEntity<?> listCategories(@RequestParam(required = false) String search,
                                            @RequestParam(required = false) Boolean active,
                                            @RequestParam(required = false) Integer page,
                                            @RequestParam(required = false) Integer size) {
        PageData<ParentCategoryResponse> pageData = catService.listCategories(search, active, page, size);
        return ok("Categories fetched.", pageData);
    }


    /**
     * Get parent category details
     */
    @GetMapping("/categories/{id}")
    public ResponseEntity<?> categoryDetails(@PathVariable UUID id) {
        CategoryDetailResponse data = catService.categoryDetails(id);
        return ok("Category fetched.", data);
    }


    /**
     * Dropdown: active parent categories only.
     */
    @GetMapping("/categories/options")
    public ResponseEntity<?> categoryOptions() {
        List<CategoryOption> data = catService.activeCategories();
        return ok("Categories fetched.", data);
    }


    /**
     * Storefront menu: Provides active parent categories + their active sub-categories
     */
    @GetMapping("/categories")
    public ResponseEntity<?> categories() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                .body(ApiResponse.success("SUCCESS", "Categories fetched.", catService.categoryPublicTree()));
    }


    // ------------------------------------------------------------------------------ sub-categories

    /**
     * Create new sub-category
     */
    @PostMapping("/sub-category")
    public ResponseEntity<?> createSubCategory(@Valid @RequestBody SubCategoryRequest request,
                                               HttpServletRequest http) {
        UUID adminId = adminResolver.resolve(http);
        SubCategoryResponse data = subCatService.createSubCategory(adminId, request);
        return created("Sub-category added.", data);
    }


    /**
     * Update sub-category
     */
    @PutMapping("/sub-category/{id}")
    public ResponseEntity<?> updateSubCategory(@PathVariable UUID id,
                                               @Valid @RequestBody SubCategoryRequest request) {
        SubCategoryResponse data = subCatService.updateSubCategory(id, request);
        return ok("Sub-category updated.", data);
    }


    /**
     * Update sub-category status
     */
    @PatchMapping("/sub-category/{id}/status")
    public ResponseEntity<?> subCategoryStatus(@PathVariable UUID id,
                                               @Valid @RequestBody StatusRequest request) {
        SubCategoryResponse data = subCatService.setSubCategoryStatus(id, request.active());
        return ok(request.active() ? "Sub-category activated." : "Sub-category deactivated.", data);
    }


    /**
     * Delete sub-category (soft)
     */
    @DeleteMapping("/sub-category/{id}")
    public ResponseEntity<?> deleteSubCategory(@PathVariable UUID id) {
        subCatService.deleteSubCategory(id);
        return ok("Sub-category deleted.", null);
    }


    /**
     * Get sub-categoryService listing
     */
    @GetMapping("/sub-category")
    public ResponseEntity<?> listSubCategories(@RequestParam(required = false) UUID categoryId,
                                               @RequestParam(required = false) String search,
                                               @RequestParam(required = false) Boolean active,
                                               @RequestParam(required = false) Integer page,
                                               @RequestParam(required = false) Integer size) {
        PageData<SubCategoryResponse> data = subCatService.listSubCategories(categoryId, search, active, page, size);
        return ok("Sub-categoryService fetched.", data);
    }


    /**
     * Get sub-category details
     */
    @GetMapping("/sub-category/{id}")
    public ResponseEntity<?> subCategoryDetails(@PathVariable UUID id) {
        SubCategoryResponse data = subCatService.subCategoryDetails(id);
        return ok("Sub-category fetched.", data);
    }


    /**
     * Dropdown: active sub-categories of a parent category.
     */
    @GetMapping("/categoryService/{id}/sub-categoryService/options")
    public ResponseEntity<?> subCategoryOptions(@PathVariable UUID id) {
        List<CategoryOption> options = subCatService.activeSubCategories(id);
        return ok("Sub-categoryService fetched.", options);
    }


    //  --------------------------------------------------- variations set

    /**
     * Provides variation details of sub-category, including colors & sizes
     * Needed for add-product form after the sub-category is chosen.
     */
    @GetMapping("/sub-categoryService/{id}/form-config")
    public ResponseEntity<?> formConfig(@PathVariable UUID id) {
        FormConfigResponse data = formConfig.variationsForSubCategory(id);
        return ok("Form configuration fetched.", data);
    }
}
