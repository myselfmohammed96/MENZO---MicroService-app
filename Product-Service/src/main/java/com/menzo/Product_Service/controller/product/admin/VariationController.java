package com.menzo.Product_Service.controller.product.admin;

import com.menzo.Product_Service.product.dto.PageData;
import com.menzo.Product_Service.product.dto.category.CategoryRequests.StatusRequest;
import com.menzo.Product_Service.product.dto.variation.AbbreviationSuggestions;
import com.menzo.Product_Service.product.dto.variation.VariationRequests.ColorRequest;
import com.menzo.Product_Service.product.dto.variation.VariationRequests.OptionRequest;
import com.menzo.Product_Service.product.dto.variation.VariationRequests.VariationRequest;
import com.menzo.Product_Service.product.dto.variation.VariationResponses.*;
import com.menzo.Product_Service.product.service.variation.OptionService;
import com.menzo.Product_Service.product.service.variation.SystemVariationService;
import com.menzo.Product_Service.product.service.variation.VariationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.menzo.Product_Service.product.dto.Api.created;
import static com.menzo.Product_Service.product.dto.Api.ok;

@RestController
@RequestMapping("/internal/v1/admin/catalog")
@RequiredArgsConstructor
public class VariationController {

    private final VariationService vService;
    private final OptionService oService;
    private final SystemVariationService systemVariationService;


    //  ---------------------------------------------------------- variations

    /**
     * Provide variations listing
     */
    @GetMapping("/variations")
    public ResponseEntity<?> listVariations(@RequestParam(required = false) String search,
                                            @RequestParam(required = false) Boolean active,
                                            @RequestParam(required = false) Integer page,
                                            @RequestParam(required = false) Integer size) {
        PageData<VariationResponse> data = vService.listVariations(search, active, page, size);
        return ok("Variations fetched.", data);
    }


    /**
     * Provide variation details
     */
    @GetMapping("/variations/{id}")
    public ResponseEntity<?> variationDetails(@PathVariable UUID id) {
        VariationDetailResponse data = vService.variationDetails(id);
        return ok("Variation fetched.", data);
    }


    /**
     * Create new variation
     */
    @PostMapping("/variations")
    public ResponseEntity<?> createVariation(@Valid @RequestBody VariationRequest request) {
        VariationResponse data = vService.createVariation(request);
        return created("Variation added.", data);
    }


    /**
     * Update variation
     */
    @PutMapping("/variations/{id}")
    public ResponseEntity<?> updateVariation(@PathVariable UUID id,
                                             @Valid @RequestBody VariationRequest request) {
        VariationResponse data = vService.updateVariation(id, request);
        return ok("Variation updated.", data);
    }


    /**
     * Update variation status
     */
    @PatchMapping("/variations/{id}/status")
    public ResponseEntity<?> variationStatus(@PathVariable UUID id,
                                             @Valid @RequestBody StatusRequest request) {
        VariationResponse data = vService.setVariationStatus(id, request.active());
        return ok(request.active() ? "Variation activated." : "Variation deactivated.", data);
    }


    /**
     * Delete variation (soft)
     */
    @DeleteMapping("/variations/{id}")
    public ResponseEntity<?> deleteVariation(@PathVariable UUID id) {
        vService.deleteVariation(id);
        return ok("Variation deleted.", null);
    }


    //  -------------------------------------------------------------- options

    /**
     * Get options listing
     */
    @GetMapping("/variations/{id}/options")
    public ResponseEntity<?> listOptions(@PathVariable UUID id,
                                         @RequestParam(required = false) String search,
                                         @RequestParam(required = false) Boolean active) {
        List<OptionResponse> data = oService.listOptions(id, search, active);
        return ok("Options fetched.", data);
    }


    /**
     * Create new option
     */
    @PostMapping("/variations/{id}/options")
    public ResponseEntity<?> createOption(@PathVariable UUID id,
                                          @Valid @RequestBody OptionRequest request) {
        OptionResponse data = oService.createOption(id, request);
        return created("Option added.", data);
    }


    /**
     * Update option
     */
    @PutMapping("/options/{id}")
    public ResponseEntity<?> updateOption(@PathVariable UUID id,
                                          @Valid @RequestBody OptionRequest request) {
        OptionResponse data = oService.updateOption(id, request);
        return ok("Option updated.", data);
    }


    /**
     * Update option status
     */
    @PatchMapping("/options/{id}/status")
    public ResponseEntity<?> optionStatus(@PathVariable UUID id,
                                          @Valid @RequestBody StatusRequest request) {
        OptionResponse data = oService.setOptionStatus(id, request.active());
        return ok(request.active() ? "Option activated." : "Option deactivated.", data);
    }


    /**
     * Delete option (soft)
     */
    @DeleteMapping("/options/{id}")
    public ResponseEntity<?> deleteOption(@PathVariable UUID id) {
        oService.deleteOption(id);
        return ok("Option deleted.", null);
    }


    // ------------------------------------------------------------ colours & sizes (shortcuts for the product form)

    /**
     * Provide colors list
     */
    @GetMapping("/colors")
    public ResponseEntity<?> colors(@RequestParam(required = false) String search,
                                    @RequestParam(required = false) Boolean active) {
        List<OptionResponse> data = systemVariationService.listColors(search, active);
        return ok("Colours fetched.", data);
    }


    /**
     *
     */
    /** Add a colour on the spot: name + hex or rgb (+ optional abbreviation; one is generated otherwise). */
    @PostMapping("/colors")
    public ResponseEntity<?> createColor(@Valid @RequestBody ColorRequest request) {
        ColorCreatedResponse data = systemVariationService.createColor(request);
        return created("Colour added.", data);
    }


    /**
     * Provide color code/abbreviation suggestions
     */
    @GetMapping("/colors/abbreviation-suggestions")
    public ResponseEntity<?> colorAbbreviations(@RequestParam String name) {
        AbbreviationSuggestions data = systemVariationService.suggestColorCodes(name);
        return ok("Suggestions fetched.", data);
    }


    /**
     *
     */
    @GetMapping("/sizes")
    public ResponseEntity<?> sizes(@RequestParam(required = false) Boolean active) {
        List<OptionResponse> data = systemVariationService.listSizes(active);
        return ok("Sizes fetched.", data);
    }
}
