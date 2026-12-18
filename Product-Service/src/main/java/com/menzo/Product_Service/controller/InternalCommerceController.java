package com.menzo.Product_Service.controller;

//import com.example.productservice.catalog.common.CatalogApiResponse;
//import com.example.productservice.commerce.dto.CommerceDtos.*;
//import com.example.productservice.commerce.service.CommerceLookupService;
import com.menzo.Product_Service.dto.CommerceDtos;
import com.menzo.Product_Service.service.CommerceLookupService;
import com.menzo.Product_Service.global.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Used by order-service (cart, checkout, orders), marketing-service (share, coupon rules). Not routed by the gateway. */
@RestController
@RequestMapping("/internal/v1/commerce")
@RequiredArgsConstructor
public class InternalCommerceController {

    private final CommerceLookupService lookup;

    @PostMapping("/items/lookup")
    public ResponseEntity<ApiResponse<?>> items(@Valid @RequestBody CommerceDtos.ItemLookupRequest r) {
        return ResponseEntity.ok(ApiResponse.success("SUCCESS", "Items fetched.", lookup.items(r.itemIds())));
    }

    @PostMapping("/cards/lookup")
    public ResponseEntity<ApiResponse<?>> cards(@Valid @RequestBody CommerceDtos.CardLookupRequest r) {
        return ResponseEntity.ok(ApiResponse.success("SUCCESS", "Products fetched.", lookup.cards(r.entries())));
    }
}
