package com.menzo.Product_Service.controller.product.admin;

import com.menzo.Product_Service.global.feignclient.CountryClient.Country;
import com.menzo.Product_Service.global.feignclient.CountryClient.Suggestions;
import com.menzo.Product_Service.product.common.AdminIdResolver;
import com.menzo.Product_Service.product.dto.CompanyDtos.CompanyResponse;
import com.menzo.Product_Service.product.dto.CompanyDtos.CompanyRequest;
import com.menzo.Product_Service.product.dto.CompanyDtos.CountryRequest;
import com.menzo.Product_Service.product.dto.PageData;
import com.menzo.Product_Service.product.service.CompanyService;
import com.menzo.Product_Service.product.service.CountryGateway;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import static com.menzo.Product_Service.product.dto.Api.created;
import static com.menzo.Product_Service.product.dto.Api.ok;

/**
 * APIs for
 *  - product manufacturer & packer companies
 *  - product countries of origin
 */
@RestController
@RequestMapping("/internal/v1/admin/catalog")
@RequiredArgsConstructor
public class ProductInfoController {

    private final CompanyService companyService;
    private final CountryGateway countryGateway;
    private final AdminIdResolver adminResolver;


    //  ------------------------------------------------------------------ companies

    /**
     * Provide companies listing
     */
    @GetMapping("/companies")
    public ResponseEntity<?> listCompanies(@RequestParam(required = false) String search,
                                           @RequestParam(required = false) Integer page,
                                           @RequestParam(required = false) Integer size) {
        PageData<CompanyResponse> data = companyService.list(search, page, size);
        return ok("Companies fetched.", data);
    }


    /**
     * Provide company by company ID
     */
    @GetMapping("/companies/{id}")
    public ResponseEntity<?> getCompany(@PathVariable UUID companyId) {
        CompanyResponse data = companyService.get(companyId);
        return ok("Company fetched.", data);
    }


    /**
     * Create new company
     */
    @PostMapping("/companies")
    public ResponseEntity<?> createCompany(@Valid @RequestBody CompanyRequest request,
                                           HttpServletRequest http) {
        UUID adminId = adminResolver.resolve(http);
        CompanyResponse data = companyService.create(adminId, request);
        return created("Company added.", data);
    }


    /**
     * Update company
     */
    @PutMapping("/companies/{id}")
    public ResponseEntity<?> updateCompany(@PathVariable UUID companyId,
                                           @Valid @RequestBody CompanyRequest request) {
        CompanyResponse data = companyService.update(companyId, request);
        return ok("Company updated.", data);
    }


    /**
     * Delete company (soft)
     */
    @DeleteMapping("/companies/{id}")
    public ResponseEntity<?> deleteCompany(@PathVariable UUID companyId) {
        companyService.delete(companyId);
        return ok("Company deleted.", null);
    }


    // ------------------------------------------------------------ countries (owned by user-service)

    /**
     * Provide country suggestions
     */
    @GetMapping("/countries")
    public ResponseEntity<?> countrySuggestions(@RequestParam(required = false) String query,
                                                @RequestParam(required = false) Integer limit) {
        Suggestions data = countryGateway.suggestCountries(query, limit);
        return ok("Countries fetched.", data);
    }


    /**
     * Add new country and return
     */
    @PostMapping("/countries")
    public ResponseEntity<?> addCountry(@Valid @RequestBody CountryRequest request) {
        Country country = countryGateway.createCountry(request.name());
        return created("Country added.", country);
    }
}
