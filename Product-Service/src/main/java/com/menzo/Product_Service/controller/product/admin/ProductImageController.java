package com.menzo.Product_Service.controller.product.admin;

import com.menzo.Product_Service.product.common.AdminIdResolver;
import com.menzo.Product_Service.product.dto.ImageDtos;
import com.menzo.Product_Service.product.dto.product.response.admin.AdminProductDetail;
import com.menzo.Product_Service.product.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

import static com.menzo.Product_Service.product.dto.Api.created;
import static com.menzo.Product_Service.product.dto.Api.ok;

@RestController
@RequestMapping("/internal/v1/admin/catalog")
@RequiredArgsConstructor
public class ProductImageController {

    private final ProductService products;
    private final StagedImageService staged;
    private final AdminIdResolver admin;


    /**
     *
     */
    /** Step 1 of every image flow: upload files (multipart field "files"), get ids back, then refer to the ids from the create/add APIs. */
    @PostMapping(value = "/images/staged", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> upload(@RequestParam("files") List<MultipartFile> files,
                                    HttpServletRequest req) {
        List<ImageDtos.StagedImageResponse> data = staged.upload(admin.resolve(req), files);
        return created("Images uploaded.", data);
    }


    /**
     *
     */
    @DeleteMapping("/images/staged/{id}")
    public ResponseEntity<?> deleteStaged(@PathVariable UUID id,
                                          HttpServletRequest req) {
        staged.delete(admin.resolve(req), id);
        return ok("Image removed.", null);
    }


    /**
     *
     */
    @PostMapping("/variants/{id}/images")
    public ResponseEntity<?> addImages(@PathVariable UUID id,
                                       @Valid @RequestBody ImageDtos.AddImagesRequest r,
                                       HttpServletRequest req) {
        AdminProductDetail data = products.addImages(id, admin.resolve(req), r);
        return created("Images added.", data);
    }


    /**
     *
     */
    @PatchMapping("/variants/{id}/images/order")
    public ResponseEntity<?> reorder(@PathVariable UUID id,
                                     @Valid @RequestBody ImageDtos.ReorderRequest r) {
        AdminProductDetail data = products.reorderImages(id, r);
        return ok("Images reordered.", data);
    }


    /**
     *
     */
    @PatchMapping("/images/{id}/primary")
    public ResponseEntity<?> primary(@PathVariable UUID id) {
        AdminProductDetail data = products.setPrimaryImage(id);
        return ok("Primary image changed.", data);
    }


    /**
     * Delete
     */
    @DeleteMapping("/images/{id}")
    public ResponseEntity<?> deleteImage(@PathVariable UUID id) {
        AdminProductDetail data = products.deleteImage(id);
        return ok("Image deleted.", data);
    }
}
