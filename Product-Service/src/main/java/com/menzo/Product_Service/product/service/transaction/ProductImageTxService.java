package com.menzo.Product_Service.product.service.transaction;

import com.menzo.Product_Service.global.config.CatalogProperties;
import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.dto.ImageDtos.ImageRef;
import com.menzo.Product_Service.product.entity.product.Product;
import com.menzo.Product_Service.product.entity.product.ProductImage;
import com.menzo.Product_Service.product.entity.product.ProductVariant;
import com.menzo.Product_Service.product.service.Written;
import com.menzo.Product_Service.repository.product.ImageRepository;
import com.menzo.Product_Service.repository.product.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductImageTxService {

    private final ProductRepository productRepo;
    private final ImageRepository imageRepo;
    private final CatalogProperties props;
    private final ProductTxUtilProvider util;


    /**
     * Add new image
     */
    @Transactional
    public Written addImages(UUID variantId, UUID adminId, List<ImageRef> imageRefs) {
        Product product = productRepo.lockByVariantId(variantId)
                .orElseThrow(() -> new CatalogException(ErrorCode.VARIANT_NOT_FOUND, "Colour not found."));
        ProductVariant variant = util.variant(variantId);
        List<ProductImage> existingImages = imageRepo.findByVariant(variantId);
        //  max image count check
        if (existingImages.size() + imageRefs.size() > props.maxImagesPerVariant()) {
            throw new CatalogException(ErrorCode.IMAGE_COUNT_INVALID, "A colour can have at most " + props.maxImagesPerVariant() + " images (it has " + existingImages.size() + ").");
        }
        //  add images
        util.attachImages(adminId, variant, imageRefs, existingImages, "images");
        return Written.of(product.getProductId());
    }


    /**
     * Reorder images
     */
    @Transactional
    public Written reorderImages(UUID variantId, List<UUID> orderedIds, UUID primaryId) {
        Product product = productRepo.lockByVariantId(variantId)
                .orElseThrow(() -> new CatalogException(ErrorCode.VARIANT_NOT_FOUND, "Colour not found."));
        util.variant(variantId);        //  check existence
        List<ProductImage> existingImages = imageRepo.findByVariant(variantId);
        Set<UUID> imageIds = existingImages.stream()
                .map(ProductImage::getProductImageId)
                .collect(Collectors.toSet());
        //  duplicate check
        if (orderedIds.size() != imageIds.size() || !imageIds.equals(new HashSet<>(orderedIds))) {
            throw CatalogException.invalid("orderedImageIds", "Send every image of this colour exactly once.");
        }

        UUID primary = primaryId != null
                ? primaryId
                : existingImages.stream().filter(ProductImage::isPrimaryImage).map(ProductImage::getProductImageId).findFirst().orElse(orderedIds.get(0));
        if (!imageIds.contains(primary)) {
            throw CatalogException.invalid("primaryImageId", "Not an image of this colour.");
        }
        //  re-order image
        Map<UUID, ProductImage> imagesById = existingImages.stream()
                .collect(Collectors.toMap(ProductImage::getProductImageId, x -> x));
        for (int i = 0; i < orderedIds.size(); i++) {
            ProductImage img = imagesById.get(orderedIds.get(i));
            img.setImageOrder(i + 1);
            img.setPrimaryImage(img.getProductImageId().equals(primary));
        }
        return Written.of(product.getProductId());
    }


    /**
     * Set primary image
     */
    @Transactional
    public Written setPrimaryImage(UUID imageId) {
        Product product = productRepo.lockByImageId(imageId)
                .orElseThrow(() -> new CatalogException(ErrorCode.IMAGE_NOT_FOUND, "Image not found."));
        ProductImage targetImage = imageRepo.findLiveById(imageId)
                .orElseThrow(() -> new CatalogException(ErrorCode.IMAGE_NOT_FOUND, "Image not found."));
        for (ProductImage i : imageRepo.findByVariant(targetImage.getVariant().getVariantId())) {
            i.setPrimaryImage(i.getProductImageId().equals(imageId));
        }
        return Written.of(product.getProductId());
    }


    /**
     * Delete product image
     */
    @Transactional
    public Written deleteImage(UUID imageId) {
        Product product = productRepo.lockByImageId(imageId)
                .orElseThrow(() -> new CatalogException(ErrorCode.IMAGE_NOT_FOUND, "Image not found."));
        ProductImage targetImage = imageRepo.findLiveById(imageId)
                .orElseThrow(() -> new CatalogException(ErrorCode.IMAGE_NOT_FOUND, "Image not found."));

        UUID variantId = targetImage.getVariant().getVariantId();
        //  get all images of the same product variant
        List<ProductImage> allImages = imageRepo.findByVariant(variantId);
        if (allImages.size() - 1 < props.minImagesPerVariant()) {
            throw new CatalogException(ErrorCode.IMAGE_COUNT_INVALID,
                    "A colour needs at least " + props.minImagesPerVariant() + " images. Add a new image before removing this one.");
        }
        //  get rest of the companion images of the target image
        List<ProductImage> restOfImages = allImages.stream()
                .filter(i -> !i.getProductImageId().equals(imageId))
                .toList();
        //  delete target image
        imageRepo.delete(targetImage);
        //  reset image order & primary image: for rest of the images
        for (int i = 0; i < restOfImages.size(); i++) {
            restOfImages.get(i).setImageOrder(i + 1);
            restOfImages.get(i).setPrimaryImage(targetImage.isPrimaryImage() ? i == 0 : restOfImages.get(i).isPrimaryImage());
        }
        imageRepo.flush();
        return new Written(product.getProductId(), List.<String[]>of(new String[]{targetImage.getImageUrl(), targetImage.getThumbUrl()}));
    }
}
