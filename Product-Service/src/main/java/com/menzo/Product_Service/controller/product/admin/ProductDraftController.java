package com.menzo.Product_Service.controller.product.admin;

import com.menzo.Product_Service.product.common.AdminIdResolver;
import com.menzo.Product_Service.product.dto.DraftDtos;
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

@RestController
@RequestMapping("/internal/v1/admin/catalog")
@RequiredArgsConstructor
public class ProductDraftController {

    private final ProductService products;
    private final ProductViewService views;
    private final ProductQueryService queries;
    private final StagedImageService staged;
    private final SkuService skus;
    private final DraftService drafts;
    private final AdminIdResolver admin;


    // ------------------------------------------------------------ drafts (per admin)


    /**
     *
     */
    @GetMapping("/drafts")
    public ResponseEntity<?> listDrafts(HttpServletRequest req) {
        List<DraftDtos.DraftSummary> data = drafts.list(admin.resolve(req));
        return ok("Drafts fetched.", data);
    }


    /**
     *
     */
    @GetMapping("/drafts/{id}")
    public ResponseEntity<?> draft(@PathVariable UUID id,
                                   HttpServletRequest req) {
        DraftDtos.DraftResponse data = drafts.get(admin.resolve(req), id);
        return ok("Draft fetched.", data);
    }


    /**
     *
     */
    @PostMapping("/drafts")
    public ResponseEntity<?> createDraft(@Valid @RequestBody DraftDtos.DraftRequest r,
                                         HttpServletRequest req) {
        DraftDtos.DraftResponse data = drafts.create(admin.resolve(req), r);
        return created("Draft saved.", data);
    }


    /**
     *
     */
    @PutMapping("/drafts/{id}")
    public ResponseEntity<?> updateDraft(@PathVariable UUID id,
                                         @Valid @RequestBody DraftDtos.DraftRequest r,
                                         HttpServletRequest req) {
        DraftDtos.DraftResponse data = drafts.update(admin.resolve(req), id, r);
        return ok("Draft saved.", data);
    }


    /**
     *
     */
    @DeleteMapping("/drafts/{id}")
    public ResponseEntity<?> deleteDraft(@PathVariable UUID id,
                                         HttpServletRequest req) {
        drafts.delete(admin.resolve(req), id);
        return ok("Draft deleted.", null);
    }
}
