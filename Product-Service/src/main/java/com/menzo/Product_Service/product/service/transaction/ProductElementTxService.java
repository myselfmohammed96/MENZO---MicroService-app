package com.menzo.Product_Service.product.service.transaction;

import com.menzo.Product_Service.global.config.CatalogProperties;
import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.dto.product.ProductRequests.VariantInput;
import com.menzo.Product_Service.product.dto.product.ProductRequests.SizeInput;
import com.menzo.Product_Service.product.dto.product.ProductRequests.ItemUpdateRequest;
import com.menzo.Product_Service.product.entity.category.CodeSequence;
import com.menzo.Product_Service.product.entity.category.ProductCategory;
import com.menzo.Product_Service.product.entity.product.Product;
import com.menzo.Product_Service.product.entity.product.ProductAttribute;
import com.menzo.Product_Service.product.entity.product.ProductItem;
import com.menzo.Product_Service.product.entity.product.ProductVariant;
import com.menzo.Product_Service.product.entity.variation.VariationOption;
import com.menzo.Product_Service.product.service.Written;
import com.menzo.Product_Service.repository.product.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductElementTxService {

    private final ProductRepository productRepo;
    private final VariantRepository variantRepo;
    private final ItemRepository itemRepo;
    private final AttributeRepository attributeRepo;
    private final CodeSequenceRepository sequenceRepo;
    private final CategoryRepository categoryRepo;

    private final ProductTxUtilProvider util;
    private final CatalogProperties props;
    private final Clock clock;


    //  ------------------------------------------------------------------- color (variants)

    /**
     * Add new product variant (color)
     */
    @Transactional
    public Written addVariant(UUID productId, UUID adminId, VariantInput request) {
        Product product = util.lock(productId);
        ProductCategory subCategory = categoryRepo.findLiveById(product.getSubCategory().getCategoryId())
                .orElseThrow();
        //  check for max variant per product limit
        if (variantRepo.countLiveByProduct(productId) >= props.maxVariantsPerProduct()) {
            throw new CatalogException(ErrorCode.LIMIT_REACHED, "A product can have at most " + props.maxVariantsPerProduct() + " colours.");
        }
        //  get product attributes
        List<VariationOption> attrOptions = attributeRepo.findByProduct(productId).stream()
                .map(ProductAttribute::getOption)
                .toList();
        //  get seq ???
        long seq = sequenceRepo.findById(subCategory.getCategoryId())
                .map(CodeSequence::getNextValue)
                .orElse(1L);
        //  validate product variant doesn't already present for given color
        Optional<ProductVariant> existing = variantRepo.findByProductAndColor(productId, request.colorOptionId());
        List<String[]> garbage = new ArrayList<>();
        if (existing.isPresent() && !existing.get().isDeleted()) {
            throw new CatalogException(ErrorCode.DUPLICATE_VARIANT, "This colour is already on the product.");
        }
        //  create new variant
        util.newVariant(
                adminId,
                product,
                subCategory,
                request,
                "variant",
                attrOptions,
                seq,
                Set.of(),
                existing.orElse(null),
                garbage
        );
        return new Written(productId, garbage);
    }


    /**
     * Update variant status (active/inactive)
     */
    @Transactional
    public Written setVariantActive(UUID variantId, boolean active) {
        Product product = productRepo.lockByVariantId(variantId)
                .orElseThrow(() -> new CatalogException(ErrorCode.VARIANT_NOT_FOUND, "Colour not found."));
        ProductVariant variant = util.variant(variantId);
        variant.setActive(active);
        return Written.of(product.getProductId());
    }


    /**
     * Delete product variant (soft)
     */
    @Transactional
    public Written deleteVariant(UUID variantId) {
        Product product = productRepo.lockByVariantId(variantId)
                .orElseThrow(() -> new CatalogException(ErrorCode.VARIANT_NOT_FOUND, "Colour not found."));
        ProductVariant variant = util.variant(variantId);
        //  validation to retain min product variant
        if (variantRepo.countLiveByProduct(product.getProductId()) <= 1) {
            throw new CatalogException(ErrorCode.LAST_ITEM, "A product needs at least one colour. Add another colour first, or delete the product.");
        }
        variant.setDeleted(true);
        variant.setActive(false);
        variant.setDeletedAt(LocalDateTime.now(clock));
        return Written.of(product.getProductId());
    }


    //  ------------------------------------------------------------------ size (items)

    /**
     * Add new product items (sizes)
     */
    @Transactional
    public Written addItems(UUID variantId, List<SizeInput> sizes) {
        Product product = productRepo.lockByVariantId(variantId)
                .orElseThrow(() -> new CatalogException(ErrorCode.VARIANT_NOT_FOUND, "Colour not found."));
        ProductVariant variant = util.variant(variantId);
        //  max items per variant limit check
        if (itemRepo.countLiveByVariant(variantId) + sizes.size() > props.maxSizesPerVariant() + 5) {                 // generous: revived sizes aren't new
            throw new CatalogException(ErrorCode.LIMIT_REACHED, "Too many sizes for one colour.");
        }
        //  upsert items (add new ones)
        util.upsertItems(variant, sizes, "sizes");
        if (itemRepo.countLiveByVariant(variantId) > props.maxSizesPerVariant()) {
            throw new CatalogException(ErrorCode.LIMIT_REACHED, "A colour can have at most " + props.maxSizesPerVariant() + " sizes.");
        }
        return Written.of(product.getProductId());
    }


    /**
     * Update product item
     */
    @Transactional
    public Written updateItem(UUID itemId, ItemUpdateRequest request) {
        Product product = productRepo.lockByItemId(itemId)
                .orElseThrow(() -> new CatalogException(ErrorCode.ITEM_NOT_FOUND, "Size not found."));
        ProductItem item = item(itemId);
        if (request.version() != null && !request.version().equals(item.getVersion())) {
            throw new CatalogException(ErrorCode.VERSION_CONFLICT, "This size was changed by someone else. Please reload and try again.");
        }
        BigDecimal[] prices = util.prices("", request.sellingPrice(), request.mrp(), request.minSellingPrice());
        item.setQtyInStock(request.qtyInStock());
        item.setSellingPrice(prices[0]);
        item.setMrp(prices[1]);
        item.setMinSellingPrice(prices[2]);
        return Written.of(product.getProductId());
    }


    /**
     * Update product item status (active/inactive)
     */
    @Transactional
    public Written setItemActive(UUID itemId, boolean active) {
        Product product = productRepo.lockByItemId(itemId)
                .orElseThrow(() -> new CatalogException(ErrorCode.ITEM_NOT_FOUND, "Size not found."));
        item(itemId).setActive(active);
        return Written.of(product.getProductId());
    }


    /**
     * Delete product item (soft)
     */
    @Transactional
    public Written deleteItem(UUID itemId) {
        Product product = productRepo.lockByItemId(itemId)
                .orElseThrow(() -> new CatalogException(ErrorCode.ITEM_NOT_FOUND, "Size not found."));
        ProductItem item = item(itemId);
        if (itemRepo.countLiveByVariant(item.getVariant().getVariantId()) <= 1) {
            throw new CatalogException(ErrorCode.LAST_ITEM, "A colour needs at least one size. Add another size first, or delete the colour.");
        }
        item.setDeleted(true);
        item.setActive(false);
        item.setDeletedAt(LocalDateTime.now(clock));
        return Written.of(product.getProductId());
    }


    //  ------------------------------------------------------------------- helper

    /**
     * provide live product item by item ID
     */
    private ProductItem item(UUID itemId) {
        return itemRepo.findLiveById(itemId)
                .orElseThrow(() -> new CatalogException(ErrorCode.ITEM_NOT_FOUND, "Size not found."));
    }
}
