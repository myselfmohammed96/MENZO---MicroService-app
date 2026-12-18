package com.menzo.Product_Service.global.feignclient;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** The country list lives in user-service (shared with addresses). product-service stores only the country id. */
@FeignClient(
        name = "user-service",
        contextId = "countryClient",
        path = "/internal/v1/countries",
        configuration = CatalogFeignConfig.class
)
public interface CountryClient {

    //  ------------------------------------------------------------------------- APIs

    /**
     * Provide country suggestions
     */
    @GetMapping
    Envelope<Suggestions> suggest(@RequestParam(name = "query", required = false) String query,
                                  @RequestParam(name = "limit", required = false) Integer limit);


    /**
     * Country lookup by multiple country IDs (separated bt comma)
     */
    @GetMapping("/lookup")
    Envelope<List<Country>> lookup(@RequestParam("ids") String commaSeparatedIds);


    /**
     * Create new country
     */
    @PostMapping
    Envelope<Country> create(@RequestBody CreateCountry request);


    //  ------------------------------------------------------------------------- DTOs

    record Envelope<T>(boolean success, String code, String message, T data) {
    }

    record Country(UUID countryId, String name) {
    }

    record Suggestions(String query, List<Country> suggestions, boolean exactMatch, boolean canAddNew) {
    }

    record CreateCountry(String name) {
    }
}
