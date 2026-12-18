package com.menzo.Product_Service.controller;

import com.example.productservice.catalog.common.AdminIdResolver;
import com.example.productservice.catalog.common.CatalogApiResponse;
import com.example.productservice.commerce.discount.DiscountDtos.*;
import com.example.productservice.commerce.discount.DiscountService;
import com.example.productservice.commerce.service.PolicyService;
import com.example.productservice.commerce.service.PolicyService.ProductPolicyRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Discounts and return/replacement policies. Reached only through admin-service (make "discounts" ADMIN-only there). */
@RestController
@RequestMapping("/internal/v1/admin/catalog")
@RequiredArgsConstructor
public class AdminCommerceController {

    private final DiscountService discounts;
    private final PolicyService policies;
    private final AdminIdResolver admin;

    private static <T> ResponseEntity<CatalogApiResponse<T>> ok(String m, T d) {
        return ResponseEntity.ok(CatalogApiResponse.success("SUCCESS", m, d));
    }

    @PostMapping("/discounts")
    public ResponseEntity<?> create(@Valid @RequestBody DiscountRequest r, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(CatalogApiResponse.success("CREATED", "Discount created.", discounts.create(admin.require(req), r)));
    }

    @GetMapping("/discounts")
    public ResponseEntity<?> list(@RequestParam(required = false) String status, @RequestParam(required = false) String scope, @RequestParam(required = false) String kind,
                                  @RequestParam(required = false) String search, @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return ok("Discounts fetched.", discounts.list(status, scope, kind, search, page, size));
    }

    @GetMapping("/discounts/{id}")
    public ResponseEntity<?> get(@PathVariable UUID id) {
        return ok("Discount fetched.", discounts.get(id));
    }

    @PutMapping("/discounts/{id}")
    public ResponseEntity<?> update(@PathVariable UUID id, @Valid @RequestBody DiscountRequest r) {
        return ok("Discount updated.", discounts.update(id, r));
    }

    @PatchMapping("/discounts/{id}/status")
    public ResponseEntity<?> status(@PathVariable UUID id, @Valid @RequestBody StatusRequest r) {
        return ok(r.active() ? "Discount switched on." : "Discount switched off.", discounts.setActive(id, r.active()));
    }

    @DeleteMapping("/discounts/{id}")
    public ResponseEntity<?> delete(@PathVariable UUID id) {
        discounts.delete(id);
        return ok("Discount deleted.", null);
    }

    /** Dry run of a discount that has not been saved. */
    @PostMapping("/discounts/preview")
    public ResponseEntity<?> preview(@Valid @RequestBody DiscountRequest r) {
        return ok("Preview ready.", discounts.preview(r));
    }

    /** Why an item costs what it costs right now. */
    @GetMapping("/items/{itemId}/price")
    public ResponseEntity<?> explain(@PathVariable UUID itemId) {
        return ok("Price explained.", discounts.explain(itemId));
    }

    @GetMapping("/products/{id}/policy")
    public ResponseEntity<?> productPolicy(@PathVariable UUID id) {
        return ok("Policy fetched.", policies.forProduct(id));
    }

    @PutMapping("/products/{id}/policy")
    public ResponseEntity<?> setProductPolicy(@PathVariable UUID id, @Valid @RequestBody ProductPolicyRequest r) {
        return ok("Policy saved.", policies.setProduct(id, r));
    }

    @GetMapping("/items/{itemId}/policy")
    public ResponseEntity<?> itemPolicy(@PathVariable UUID itemId) {
        return ok("Policy fetched.", policies.forItem(itemId));
    }

    @PutMapping("/items/{itemId}/policy")
    public ResponseEntity<?> setItemPolicy(@PathVariable UUID itemId, @Valid @RequestBody ProductPolicyRequest r) {
        return ok("Policy saved.", policies.setItem(itemId, r));
    }

    @DeleteMapping("/items/{itemId}/policy")
    public ResponseEntity<?> clearItemPolicy(@PathVariable UUID itemId) {
        policies.clearItem(itemId);
        return ok("Item policy removed. The product policy applies.", null);
    }
}
