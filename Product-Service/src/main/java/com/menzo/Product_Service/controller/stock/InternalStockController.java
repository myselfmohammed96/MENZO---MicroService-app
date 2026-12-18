package com.menzo.Product_Service.controller.stock;

import com.menzo.Product_Service.stock.StockDtos.ReserveRequest;
import com.menzo.Product_Service.stock.StockDtos.ReserveResult;
import com.menzo.Product_Service.stock.StockDtos.RefRequest;
import com.menzo.Product_Service.stock.StockDtos.RestockRequest;
import com.menzo.Product_Service.stock.StockService;
import com.menzo.Product_Service.global.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** For order-service. Not routed by the gateway. All calls are safe to repeat. */
@RestController
@RequestMapping("/internal/v1/commerce/stock")
@RequiredArgsConstructor
public class InternalStockController {

    private final StockService stock;


    /**
     *
     */
    @PostMapping("/reserve")
    public ResponseEntity<?> reserve(@Valid @RequestBody ReserveRequest request) {
        ReserveResult data = stock.reserve(request.checkoutRef(), request.lines());
        return ResponseEntity.ok(ApiResponse.success("SUCCESS", "Stock reserved.", data));
    }


    /**
     *
     */
    @PostMapping("/commit")
    public ResponseEntity<?> commit(@Valid @RequestBody RefRequest request) {
        stock.commit(request.checkoutRef());
        return ResponseEntity.ok(ApiResponse.success("SUCCESS", "Stock confirmed.", null));
    }


    /**
     *
     */
    @PostMapping("/release")
    public ResponseEntity<?> release(@Valid @RequestBody RefRequest request) {
        int data = stock.release(request.checkoutRef());
        return ResponseEntity.ok(ApiResponse.success("SUCCESS", "Stock released.", Map.of("released", data)));
    }


    /**
     *
     */
    @PostMapping("/restock")
    public ResponseEntity<?> restock(@Valid @RequestBody RestockRequest request) {
        int data = stock.restock(request.refKey(), request.lines());
        return ResponseEntity.ok(ApiResponse.success("SUCCESS", "Stock added back.", Map.of("items", data)));
    }
}
