package com.menzo.Product_Service.controller.product;

import com.menzo.Product_Service.product.dto.FilterDtos.PublicFilter;
import com.menzo.Product_Service.product.dto.product.response.customer.ProductCustomerResponses.PublicProductDetail;
import com.menzo.Product_Service.product.dto.product.response.customer.ProductCustomerResponses.PublicProductPage;
import com.menzo.Product_Service.product.dto.product.response.customer.ProductCustomerResponses.ProductFilters;
import com.menzo.Product_Service.product.service.ProductQueryService;
import com.menzo.Product_Service.product.service.ProductViewService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static com.menzo.Product_Service.product.dto.Api.ok;

/**
 * Customer side product displaying APIs:
 *  - read-only
 *  - no login needed
 *  - only approved, active, in-catalog products
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ProductPublicController {

    private final ProductQueryService queries;
    private final ProductViewService views;


    /**
     * Provide public product listing
     */
    @GetMapping("/products")
    public ResponseEntity<?> list(@RequestParam(required = false) String search,
                                  @RequestParam(required = false) UUID categoryId,
                                  @RequestParam(required = false) UUID subCategoryId,
                                  @RequestParam(required = false) List<UUID> colors,
                                  @RequestParam(required = false) List<UUID> sizes,
                                  @RequestParam(required = false) BigDecimal minPrice,
                                  @RequestParam(required = false) BigDecimal maxPrice,
                                  @RequestParam(required = false) Boolean inStock,
                                  @RequestParam(required = false) String sort,
                                  @RequestParam(required = false) Integer page,
                                  @RequestParam(required = false) Integer size) {
        PublicProductPage data = queries.publicList(new PublicFilter(
                search,
                categoryId,
                subCategoryId,
                colors,
                sizes,
                minPrice,
                maxPrice,
                inStock,
                sort,
                page,
                size
        ));
        return ok("Products fetched.", data);
    }


    /**
     * Provide public product details
     */
    @GetMapping("/products/{id}")
    public ResponseEntity<?> details(@PathVariable UUID id) {
        PublicProductDetail data = views.publicDetail(id);
        return ok("Product fetched.", data);
    }


    /**
     * Provide filter options filter sidebar (in product listing page)
     */
    @GetMapping("/products/filters")
    public ResponseEntity<?> filters(@RequestParam(required = false) UUID categoryId,
                                     @RequestParam(required = false) UUID subCategoryId) {
        ProductFilters data = queries.filters(categoryId, subCategoryId);
        return ok("Filters fetched.", data);
    }
}
