package com.menzo.Product_Service.product.service;

import com.menzo.Product_Service.global.config.CatalogProperties;
import com.menzo.Product_Service.product.dto.product.response.admin.Readiness;
import com.menzo.Product_Service.product.entity.product.ProductImage;
import com.menzo.Product_Service.product.entity.product.ProductItem;
import com.menzo.Product_Service.product.entity.product.ProductVariant;
import com.menzo.Product_Service.repository.product.ImageRepository;
import com.menzo.Product_Service.repository.product.ItemRepository;
import com.menzo.Product_Service.repository.product.VariantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/** "Can this product be approved / shown?" - the same rule is used for the approve button state and for the approve API itself. */
@Component
@RequiredArgsConstructor
public class ReadinessChecker {

    private final VariantRepository variantRepo;
    private final ItemRepository itemRepo;
    private final ImageRepository imageRepo;
    private final CatalogProperties props;


    /**
     * Check the Product readiness:
     * checks if all the variants has their images and items, proper and valid
     * (check used for approval and display flows)
     */
    public Readiness check(UUID productId) {
        List<String> issues = new ArrayList<>();
        List<ProductVariant> variants = this.variantRepo.findLiveByProduct(productId);
        if (variants.isEmpty()) {
            issues.add("Add at least one colour.");
            return new Readiness(false, issues);
        }
        List<UUID> variantIds = variants.stream()
                .map(ProductVariant::getVariantId)
                .toList();
        //  get product items for every product variant
        Map<UUID, List<ProductItem>> itemsByVariant = itemRepo.findLiveByVariants(variantIds).stream()
                .collect(Collectors.groupingBy(i -> i.getVariant().getVariantId()));
        //  get product images for every product variant
        Map<UUID, List<ProductImage>> imagesByVariant = imageRepo.findByVariants(variantIds).stream()
                .collect(Collectors.groupingBy(i -> i.getVariant().getVariantId()));

        //  analyze issues for every variant
        for (ProductVariant v : variants) {
            String colorLabel = v.getColor().getOptionValue();
            List<ProductImage> imgs = imagesByVariant.getOrDefault(v.getVariantId(), List.of());
            //  min image count check
            if (imgs.size() < props.minImagesPerVariant()) {
                issues.add(colorLabel + ": needs at least " + props.minImagesPerVariant() + " images (has " + imgs.size() + ").");
            }
            //  max image count check
            if (imgs.size() > props.maxImagesPerVariant()) {
                issues.add(colorLabel + ": has more than " + props.maxImagesPerVariant() + " images.");
            }
            //  check if variant has one primary image
            if (!imgs.isEmpty() && imgs.stream().noneMatch(ProductImage::isPrimaryImage)) {
                issues.add(colorLabel + ": choose a primary image.");
            }
            //  check if items list is empty
            if (itemsByVariant.getOrDefault(v.getVariantId(), List.of()).isEmpty()) {
                issues.add(colorLabel + ": add at least one size.");
            }
        }
        return new Readiness(issues.isEmpty(), issues);
    }
}
