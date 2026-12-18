package com.menzo.Product_Service.product.service.transaction;

import com.menzo.Product_Service.global.config.CatalogProperties;
import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.common.SkuSuggester;
import com.menzo.Product_Service.product.common.Validators;
import com.menzo.Product_Service.product.dto.ImageDtos.ImageRef;
import com.menzo.Product_Service.product.dto.product.ProductRequests.VariantInput;
import com.menzo.Product_Service.product.dto.product.ProductRequests.SizeInput;
import com.menzo.Product_Service.product.entity.category.ProductCategory;
import com.menzo.Product_Service.product.entity.product.*;
import com.menzo.Product_Service.product.entity.variation.Variation;
import com.menzo.Product_Service.product.entity.variation.VariationOption;
import com.menzo.Product_Service.product.service.SkuService;
import com.menzo.Product_Service.repository.product.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductTxUtilProvider {

    private final ProductRepository productRepo;
    private final VariantRepository variantRepo;
    private final ItemRepository itemRepo;
    private final ImageRepository imageRepo;
    private final StagedImageRepository stagedImageRepo;
    private final VariationOptionRepository optionRepo;

    private final SkuService skuService;
    private final CatalogProperties props;
    private final Clock clock;


    /**
     * create (or) revive product variant: 1 variant per color
     * with its items (sizes) and images.
     */
    ProductVariant newVariant(UUID adminId,
                              Product product,
                              ProductCategory subCategory,
                              VariantInput in,
                              String path,
                              List<VariationOption> attrOptions,
                              long seq,
                              Set<String> alsoTaken,
                              ProductVariant revive,
                              List<String[]> garbage) {
        //  get color option
        VariationOption color = optionRepo.findLiveById(in.colorOptionId())
                .filter(o -> Variation.COLOR.equals(o.getVariation().getSystemKey()) && o.isActive())
                .orElseThrow(() -> CatalogException.invalid(path + ".colorOptionId", "Unknown or inactive colour."));

        ProductVariant variant;
        if (revive != null) {
            //  revive the previously deleted color if exists
            //  (bring it back with its original super SKU)
            String superSku = in.superSku() == null
                    ? null
                    : in.superSku().trim().toUpperCase(Locale.ROOT);
            if (superSku != null && !superSku.isEmpty() && !superSku.equals(revive.getSuperSku())) {
                throw CatalogException.invalid(path + ".superSku", "This colour was added before; its super SKU stays " + revive.getSuperSku() + ".");
            }
            //  revive product variant
            variant = revive;
            variant.setDeleted(false);
            variant.setDeletedAt(null);
            variant.setActive(true);
            //  revive product items
            for (ProductItem old : itemRepo.findLiveByVariants(List.of(variant.getVariantId()))) {
                old.setDeleted(true);
                old.setActive(false);
                old.setDeletedAt(LocalDateTime.now(clock));
            }
            //  add to garbage & delete product images
            List<ProductImage> stale = imageRepo.findByVariant(variant.getVariantId());
            stale.forEach(i -> garbage.add(new String[]{i.getImageUrl(), i.getThumbUrl()}));
            imageRepo.deleteAll(stale);
            imageRepo.flush();
        } else {
            //  create new product variant
            //  get super SKU from input and validate (or) create new
            String sku = in.superSku() == null
                    ? ""
                    : in.superSku().trim().toUpperCase(Locale.ROOT);
            if (sku.isEmpty()) {
                List<String> free = skuService.forProduct(
                        subCategory,
                        product.getProductName(),
                        color,
                        attrOptions,
                        seq,
                        1,
                        alsoTaken::contains
                );
                sku = free.get(0);
            } else {
                if (!SkuSuggester.validSuperSku(sku)) {
                    throw CatalogException.invalid(path + ".superSku", "Super SKU must be 3-" + SkuSuggester.MAX_SUPER_SKU + " characters: letters, digits and hyphens, e.g. FSH7-BK.");
                }
                if (!sku.endsWith("-" + color.getCode())) {
                    throw CatalogException.invalid(path + ".superSku", "Super SKU must end with the colour code -" + color.getCode() + ".");
                }
                if (alsoTaken.contains(sku) || variantRepo.existsBySuperSku(sku)) {
                    throw new CatalogException(ErrorCode.DUPLICATE_SKU, "Super SKU '" + sku + "' is already used. Pick another suggestion.");
                }
            }
            variant = new ProductVariant();
            variant.setProduct(product);
            variant.setColor(color);
            variant.setSuperSku(sku);
        }
        try {
            variantRepo.saveAndFlush(variant);
        } catch (DataIntegrityViolationException ex) {
            throw new CatalogException(ErrorCode.DUPLICATE_SKU, "That super SKU or colour was just added by someone else.", ex);
        }
        //  upsert product items for every given size
        upsertItems(variant, in.sizes(), path + ".sizes");
        List<ProductImage> none = new ArrayList<>();

        //  attach latest product images
        int count = in.images().size();
        if (count < props.minImagesPerVariant() || count > props.maxImagesPerVariant()) {
            throw new CatalogException(ErrorCode.IMAGE_COUNT_INVALID, "Each colour needs " + props.minImagesPerVariant() + "-" + props.maxImagesPerVariant() + " images.")
                    .withErrors(Map.of(path + ".images", "Add " + props.minImagesPerVariant() + "-" + props.maxImagesPerVariant() + " images."));
        }
        attachImages(
                adminId,
                variant,
                in.images(),
                none,
                path + ".images"
        );
        return variant;
    }


    /**
     * upsert product item for given variant (color):
     * (update) revoke or (insert) create product item for every size input
     */
    void upsertItems(ProductVariant variant,
                     List<SizeInput> sizeInputs,
                     String path) {
        Set<UUID> sizes = new HashSet<>();
        //  add sizeInputs to sizes set, and validate duplicate sizes
        for (SizeInput s : sizeInputs) {
            if (!sizes.add(s.sizeOptionId())) {
                throw CatalogException.invalid(path, "A size is added twice.");
            }
        }
        //  get size options
        Map<UUID, VariationOption> sizeOptions = optionRepo.findLiveByIds(sizes).stream()
                .filter(o -> Variation.SIZE.equals(o.getVariation().getSystemKey()) && o.isActive())
                .collect(Collectors.toMap(VariationOption::getOptionId, o -> o));

        //  get existing product items by variant ID, for given sizes
        Map<UUID, ProductItem> existing = itemRepo.findByVariantAndSizes(variant.getVariantId(), sizes).stream()
                .collect(Collectors.toMap(i -> i.getSize().getOptionId(), i -> i));
        int idx = 0;

        //  revoke or create product item -> 1 product item per size
        for (SizeInput s : sizeInputs) {
            String at = path + "[" + idx++ + "]";
            //  get size & validate
            VariationOption size = sizeOptions.get(s.sizeOptionId());
            if (size == null) {
                throw CatalogException.invalid(at + ".sizeOptionId", "Unknown or inactive size.");
            }
            //  price handling
            BigDecimal[] pr = prices(
                    at,
                    s.sellingPrice(),
                    s.mrp(),
                    s.minSellingPrice()
            );

            //  get existing product item for given size
            ProductItem item = existing.get(size.getOptionId());
            if (item != null && !item.isDeleted()) {
                throw new CatalogException(ErrorCode.DUPLICATE_VARIANT, "Size " + size.getOptionValue() + " is already added to this colour.");
            }
            if (item == null) {
                //  create product item if not already exist
                String sku = variant.getSuperSku() + "-" + size.getCode();
                if (itemRepo.existsBySku(sku)) {
                    throw new CatalogException(ErrorCode.DUPLICATE_SKU, "SKU '" + sku + "' is already used.");
                }
                item = new ProductItem();
                item.setVariant(variant);
                item.setSize(size);
                item.setSku(sku);
            }
            item.setDeleted(false);
            item.setDeletedAt(null);
            item.setActive(true);
            item.setQtyInStock(s.qtyInStock());
            item.setSellingPrice(pr[0]);
            item.setMrp(pr[1]);
            item.setMinSellingPrice(pr[2]);
            try {
                itemRepo.saveAndFlush(item);
            } catch (DataIntegrityViolationException ex) {
                throw new CatalogException(ErrorCode.DUPLICATE_SKU, "That size was just added by someone else.", ex);
            }
        }
    }


    /**
     * attach images to the product variant: shift images from admin staging to the product images
     * staged rows are locked and removed in the same transaction (no image can be attached twice)
     */
    void attachImages(UUID adminId,
                      ProductVariant variant,
                      List<ImageRef> imageRefs,
                      List<ProductImage> existing,
                      String path) {
        //  get staged image IDs & check duplication
        List<UUID> imageIds = imageRefs.stream()
                .map(ImageRef::stagedImageId)
                .toList();
        if (new HashSet<>(imageIds).size() != imageIds.size()) {
            throw CatalogException.invalid(path, "The same image is added twice.");
        }
        //  get staged images of admin
        Map<UUID, StagedImage> adminStaged = stagedImageRepo.findUsableForUpdate(imageIds, adminId, LocalDateTime.now(clock)).stream()
                .collect(Collectors.toMap(StagedImage::getStagedImageId, s -> s));
        //  check if any image ID is missing from admin staging
        List<UUID> missing = imageIds.stream()
                .filter(i -> !adminStaged.containsKey(i))
                .toList();
        if (!missing.isEmpty()) {
            throw new CatalogException(ErrorCode.STAGED_IMAGE_NOT_FOUND,
                    missing.size() + " image(s) are no longer available (expired or already used). Please upload them again.")
                    .withErrors(Map.of(path, "Upload the missing images again.")).withData(missing);
        }

        //  get hashes (sha256) of the existing product images
        Set<String> hashes = existing.stream()
                .map(ProductImage::getSha256)
                .collect(Collectors.toCollection(HashSet::new));

        //  primary image count in image refs
        long refPrimaryCount = imageRefs.stream()
                .filter(r -> Boolean.TRUE.equals(r.primary()))
                .count();
        //  only one primary in refs
        if (refPrimaryCount > 1) {
            throw CatalogException.invalid(path, "Only one image can be primary.");
        }
        //  primary image check in existing product images
        boolean hasPrimary = existing.stream()
                .anyMatch(ProductImage::isPrimaryImage);
        if (refPrimaryCount == 1 && hasPrimary) {
            existing.forEach(i -> i.setPrimaryImage(false));        //  remove primary from existing product images
        }
        boolean needPrimary = refPrimaryCount == 1 || !hasPrimary;

        //  get max image order value of existing product images
        int maxImageOrder = existing.stream()
                .mapToInt(ProductImage::getImageOrder)
                .max()
                .orElse(0);

        //  attach each staged image to product variant
        boolean primaryAssigned = false;
        for (ImageRef ref : imageRefs) {
            StagedImage s = adminStaged.get(ref.stagedImageId());
            if (!hashes.add(s.getSha256())) {
                throw CatalogException.invalid(path, "The same picture is added twice for this colour.");
            }
            //  add product image
            ProductImage img = new ProductImage();
            img.setVariant(variant);
            img.setImageFilename(s.getFilename());
            img.setImageUrl(s.getUrl());
            img.setThumbUrl(s.getThumbUrl());
            img.setSha256(s.getSha256());
            img.setWidth(s.getWidth());
            img.setHeight(s.getHeight());
            img.setImageOrder(++maxImageOrder);

            boolean primary = needPrimary && !primaryAssigned && (refPrimaryCount == 1 ? Boolean.TRUE.equals(ref.primary()) : true);
            img.setPrimaryImage(primary);
            primaryAssigned |= primary;         //  flag primaryAssigned to true
            imageRepo.save(img);
        }
        imageRepo.flush();
        stagedImageRepo.deleteAll(adminStaged.values());              // delete staged image, as the file now belongs to the product images
    }


    /**
     *
     */
    BigDecimal[] prices(String at,
                        BigDecimal selling,
                        BigDecimal mrp,
                        BigDecimal min) {
        String p = at.isEmpty() ? "" : at + ".";
        BigDecimal s = Validators.money(p + "sellingPrice", selling, true);
        BigDecimal m = Validators.money(p + "mrp", mrp, true);
        BigDecimal lo = Validators.money(p + "minSellingPrice", min, false);
        if (s.compareTo(m) > 0) {
            throw CatalogException.invalid(p + "sellingPrice", "Selling price cannot be higher than the MRP.");
        }
        if (lo != null && lo.compareTo(s) > 0) {
            throw CatalogException.invalid(p + "minSellingPrice", "Minimum selling price cannot be higher than the selling price.");
        }
        return new BigDecimal[]{s, m, lo};
    }


    /**
     * provide live product variant (color) by variant ID
     */
    ProductVariant variant(UUID variantId) {
        return variantRepo.findLiveById(variantId)
                .orElseThrow(() -> new CatalogException(ErrorCode.VARIANT_NOT_FOUND, "Colour not found."));
    }


    /**
     * provides product by product ID (with transaction lock)
     */
    Product lock(UUID productId) {
        return productRepo.findLiveByIdForUpdate(productId)
                .orElseThrow(() -> new CatalogException(ErrorCode.PRODUCT_NOT_FOUND, "Product not found."));
    }
}
