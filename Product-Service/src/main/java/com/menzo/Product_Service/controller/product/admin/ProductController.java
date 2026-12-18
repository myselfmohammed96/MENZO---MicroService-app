package com.menzo.Product_Service.controller.product.admin;

import com.menzo.Product_Service.product.common.AdminIdResolver;
import com.menzo.Product_Service.product.dto.FilterDtos.AdminFilter;
import com.menzo.Product_Service.product.dto.category.CategoryRequests.StatusRequest;
import com.menzo.Product_Service.product.dto.product.ProductRequests.CreateProductRequest;
import com.menzo.Product_Service.product.dto.product.ProductRequests.UpdateProductRequest;
import com.menzo.Product_Service.product.dto.product.ProductRequests.RejectRequest;
import com.menzo.Product_Service.product.dto.product.ProductRequests.VariantInput;
import com.menzo.Product_Service.product.dto.product.ProductRequests.AddSizesRequest;
import com.menzo.Product_Service.product.dto.product.ProductRequests.ItemUpdateRequest;
import com.menzo.Product_Service.product.dto.product.response.admin.AdminProductDetail;
import com.menzo.Product_Service.product.dto.product.response.admin.AdminProductPage;
import com.menzo.Product_Service.product.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.menzo.Product_Service.product.dto.Api.created;
import static com.menzo.Product_Service.product.dto.Api.ok;

/**
 * Products, colours (variants), sizes (items), images, staged uploads, SKU suggestions and drafts. Reached only through admin-service.
 */
@RestController
@RequestMapping("/internal/v1/admin/catalog")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final ProductViewService productViewService;
    private final ProductQueryService productQueryService;
    private final SkuService skus;
    private final AdminIdResolver admin;


    // ------------------------------------------------------------ product query

    /**
     * Provide admin product listing
     */
    @GetMapping("/products")
    public ResponseEntity<?> adminListing(@RequestParam(required = false) String search,
                                          @RequestParam(required = false) UUID categoryId,
                                          @RequestParam(required = false) UUID subCategoryId,
                                          @RequestParam(required = false) Boolean active,
                                          @RequestParam(required = false) String approvalStatus,
                                          @RequestParam(required = false) String sort,
                                          @RequestParam(required = false) Integer page,
                                          @RequestParam(required = false) Integer size) {
        AdminProductPage data = productQueryService.adminList(new AdminFilter(
                search,
                categoryId,
                subCategoryId,
                active,
                approvalStatus,
                sort,
                page,
                size
        ));
        return ok("Products fetched.", data);
    }


    /**
     * Provide admin product details
     */
    @GetMapping("/products/{id}")
    public ResponseEntity<?> details(@PathVariable UUID id) {
        AdminProductDetail data = productViewService.adminDetail(id);
        return ok("Product fetched.", data);
    }


    //  ------------------------------------------------------------- product write

    /**
     * Add new product
     */
    @PostMapping("/products")
    public ResponseEntity<?> create(@Valid @RequestBody CreateProductRequest request,
                                    HttpServletRequest http) {
        UUID adminId = admin.resolve(http);
        AdminProductDetail data = productService.create(adminId, request);
        return created("Product added. It is waiting for approval.", data);
    }


    /**
     * Update product
     */
    @PutMapping("/products/{id}")
    public ResponseEntity<?> update(@PathVariable UUID productId,
                                    @Valid @RequestBody UpdateProductRequest request) {
        AdminProductDetail data = productService.update(productId, request);
        return ok("Product updated.", data);
    }


    /**
     * Update product active status
     */
    @PatchMapping("/products/{id}/status")
    public ResponseEntity<?> status(@PathVariable UUID productId,
                                    @Valid @RequestBody StatusRequest request) {
        AdminProductDetail data = productService.setActive(productId, request.active());
        return ok(request.active() ? "Product activated." : "Product deactivated.", data);
    }


    /**
     * Delete product (soft)
     */
    @DeleteMapping("/products/{id}")
    public ResponseEntity<?> delete(@PathVariable UUID productId) {
        productService.delete(productId);
        return ok("Product deleted.", null);
    }


    //  ---------------------------------------------------------------- product approval

    /**
     * Submit product for approval
     */
    @PostMapping("/products/{id}/submit")
    public ResponseEntity<?> submit(@PathVariable UUID productId,
                                    HttpServletRequest http) {
        UUID adminId = admin.resolve(http);
        AdminProductDetail data = productService.submit(productId, adminId);
        return ok("Product sent for approval.", data);
    }


    /**
     * Approve products
     */
    @PostMapping("/products/{id}/approve")
    public ResponseEntity<?> approve(@PathVariable UUID productId,
                                     HttpServletRequest http) {
        UUID adminId = admin.resolve(http);
        AdminProductDetail data = productService.approve(productId, adminId);
        return ok("Product approved.", data);
    }


    /**
     * Reject product approval
     */
    @PostMapping("/products/{id}/reject")
    public ResponseEntity<?> reject(@PathVariable UUID productId,
                                    @Valid @RequestBody RejectRequest request,
                                    HttpServletRequest http) {
        UUID adminId = admin.resolve(http);
        AdminProductDetail data = productService.reject(productId, adminId, request);
        return ok("Product rejected.", data);
    }


    // ------------------------------------------------------------ variants (colors)

    /**
     * Add product variant (color)
     */
    @PostMapping("/products/{id}/variants")
    public ResponseEntity<?> addVariant(@PathVariable UUID productId,
                                        @Valid @RequestBody VariantInput request,
                                        HttpServletRequest http) {
        UUID adminId = admin.resolve(http);
        AdminProductDetail data = productService.addVariant(productId, adminId, request);
        return created("Colour added.", data);
    }


    /**
     * Update product variant status (active/inactive)
     */
    @PatchMapping("/variants/{id}/status")
    public ResponseEntity<?> variantStatus(@PathVariable UUID variantId,
                                           @Valid @RequestBody StatusRequest request) {
        AdminProductDetail data = productService.setVariantActive(variantId, request.active());
        return ok(request.active() ? "Colour activated." : "Colour deactivated.", data);
    }


    /**
     * Delete product variant
     */
    @DeleteMapping("/variants/{id}")
    public ResponseEntity<?> deleteVariant(@PathVariable UUID variantId) {
        AdminProductDetail data = productService.deleteVariant(variantId);
        return ok("Colour deleted.", data);
    }


    // ------------------------------------------------------------ items (size

    /**
     * Add new product item (size)
     */
    @PostMapping("/variants/{id}/sizes")
    public ResponseEntity<?> addSizes(@PathVariable UUID variantId,
                                      @Valid @RequestBody AddSizesRequest request) {
        AdminProductDetail data = productService.addSizes(variantId, request);
        return created("Sizes added.", data);
    }


    /**
     * Update product item
     */
    @PutMapping("/items/{id}")
    public ResponseEntity<?> updateItem(@PathVariable UUID itemId,
                                        @Valid @RequestBody ItemUpdateRequest request) {
        AdminProductDetail data = productService.updateItem(itemId, request);
        return ok("Size updated.", data);
    }


    /**
     * Update product item status (active/inactive)
     */
    @PatchMapping("/items/{id}/status")
    public ResponseEntity<?> itemStatus(@PathVariable UUID itemId,
                                        @Valid @RequestBody StatusRequest request) {
        AdminProductDetail data = productService.setItemActive(itemId, request.active());
        return ok(request.active() ? "Size activated." : "Size deactivated.", data);
    }


    /**
     * Delete product item
     */
    @DeleteMapping("/items/{id}")
    public ResponseEntity<?> deleteItem(@PathVariable UUID itemId) {
        AdminProductDetail data = productService.deleteItem(itemId);
        return ok("Size deleted.", data);
    }


    // ------------------------------------------------------------ SKU suggestions

    /**
     * Provide unused short super-SKU suggestions (for color variants)
     */
    @GetMapping("/sku-suggestions")
    public ResponseEntity<?> skuSuggestions(@RequestParam UUID subCategoryId,
                                            @RequestParam String productName,
                                            @RequestParam UUID colorId,
                                            @RequestParam(required = false) List<UUID> attributeOptionIds,
                                            @RequestParam(required = false) Integer count) {
        SkuService.Suggestions data = skus.suggest(
                subCategoryId,
                productName,
                colorId,
                attributeOptionIds,
                count
        );
        return ok("Suggestions fetched.", data);
    }
}
