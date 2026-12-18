package com.menzo.Product_Service.review;

import com.example.productservice.catalog.client.CatalogFeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDateTime;
import java.util.UUID;

public final class ReviewClients {

    private ReviewClients() {
    }

    public record Envelope<T>(boolean success, String code, String message, T data) {
    }

    /** order-service: has this customer received this product? */
    @FeignClient(name = "order-service", contextId = "reviewOrderClient", path = "/internal/v1/orders", configuration = CatalogFeignConfig.class)
    public interface OrderClient {

        @GetMapping("/purchases/check")
        Envelope<Purchase> check(@RequestParam("userId") UUID userId, @RequestParam("productId") UUID productId);
    }

    /** purchased=false when nothing was delivered yet. deliveredAt is UTC "dd-MM-yyyy HH:mm:ss". */
    public record Purchase(boolean purchased, boolean inTransit, String superSku, String deliveredAt) {
    }

    @FeignClient(name = "user-service", contextId = "reviewUserClient", path = "/internal/v1/users", configuration = CatalogFeignConfig.class)
    public interface UserClient {

        @GetMapping("/{userId}/brief")
        Envelope<Brief> brief(@PathVariable("userId") UUID userId);
    }

    public record Brief(UUID userId, String name, String email, String phone, boolean active) {
    }
}
