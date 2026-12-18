package com.menzo.Product_Service.product.service.transaction;

import com.menzo.Product_Service.global.config.CatalogProperties;
import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.common.Text;
import com.menzo.Product_Service.product.common.Validators;
import com.menzo.Product_Service.product.dto.ApprovalStatus;
import com.menzo.Product_Service.product.dto.product.ProductRequests.VariantInput;
import com.menzo.Product_Service.product.dto.product.ProductRequests.UpdateProductRequest;
import com.menzo.Product_Service.product.dto.product.ProductRequests.AttributeInput;
import com.menzo.Product_Service.product.dto.product.ProductRequests.CreateProductRequest;
import com.menzo.Product_Service.product.entity.category.CodeSequence;
import com.menzo.Product_Service.product.entity.category.ProductCategory;
import com.menzo.Product_Service.product.entity.product.*;
import com.menzo.Product_Service.product.entity.variation.Variation;
import com.menzo.Product_Service.product.entity.variation.VariationOption;
import com.menzo.Product_Service.product.service.CompanyService;
import com.menzo.Product_Service.product.service.Written;
import com.menzo.Product_Service.repository.product.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Every product write. Rules that hold for all of them:
 * - the product row is locked first (PESSIMISTIC_WRITE), so counts (3-9 images, last size, last colour) and approval states can't be raced;
 * - nothing remote and no file writes here (images are already uploaded and checked: staged -> attached);
 * - nothing is hard-deleted: deleted rows keep their SKUs; image files of removed images are handed back for deletion after commit.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductWriteTxService {

    private static final UUID NONE = new UUID(0L, 0L);

    private final ProductRepository productRepo;
    private final AttributeRepository attributeRepo;
    private final CodeSequenceRepository sequenceRepo;
    private final CategoryRepository categoryRepo;
    private final VariationOptionRepository optionRepo;

    private final ProductTxUtilProvider util;
    private final CompanyService companyService;
    private final CatalogProperties props;
    private final Clock clock;


    /**
     * Create new Product
     */
    @Transactional
    public Written create(UUID adminId, CreateProductRequest request) {
        ProductCategory subCategory = categoryRepo.findLiveById(request.subCategoryId())
                .filter(ProductCategory::isSubCategory)
                .orElseThrow(() -> CatalogException.invalid("subCategoryId", "Unknown sub-category."));
        if (!subCategory.isActive() || !subCategory.getParentCategory().isActive()) {
            throw CatalogException.invalid("subCategoryId", "This category is inactive.");
        }
        String name = Validators.name(
                "name",
                "Product name",
                request.name(),
                2,
                150
        );
        //  get product attributes & hash them
        Map<UUID, VariationOption> attributes = resolveAttributes(subCategory, request.attributes());
        String hash = attributesHash(attributes);
        String nameKey = Text.normalizeKey(name);
        //  checks for product duplicates
        if (productRepo.existsLiveStyle(subCategory.getCategoryId(), nameKey, hash, NONE)) {
            throw new CatalogException(ErrorCode.DUPLICATE_PRODUCT, "A product named '" + name + "' with these options already exists in this sub-category.");
        }
        //  checks for color count per product limit
        if (request.variants().size() > props.maxVariantsPerProduct()) {
            throw CatalogException.invalid("variants", "At most " + props.maxVariantsPerProduct() + " colours per product.");
        }

        //  TODO: review (why)
        CodeSequence seq = sequenceRepo.findForUpdate(subCategory.getCategoryId())
                .orElseGet(() -> {
                    CodeSequence created = new CodeSequence();
                    created.setSubCategoryId(subCategory.getCategoryId());
                    return sequenceRepo.saveAndFlush(created);
                });
        long number = seq.getNextValue();
        seq.setNextValue(number + 1);

        //  create & save new product
        Product product = new Product();
        product.setProductCode(subCategory.getAbbreviation() + "-" + String.format("%04d", number));
        product.setSubCategory(subCategory);
        applyDetails(
                product,
                name,
                request.description(),
                request.genericName(),
                request.itemWeight(),
                request.countryOfOriginId(),
                request.manufacturerId(),
                request.packerId(),
                request.podAvailable(),
                request.freeDelivery()
        );
        product.setNameKey(nameKey);
        product.setAttributesHash(hash);
        product.setActive(request.active() == null || request.active());
        product.setApprovalStatus(ApprovalStatus.PENDING_APPROVAL);
        product.setSubmittedBy(adminId);
        try {
            productRepo.saveAndFlush(product);
        } catch (DataIntegrityViolationException ex) {
            throw new CatalogException(ErrorCode.DUPLICATE_PRODUCT, "This product was just created by someone else. Please reload.", ex);
        }
        //  save product attributes
        saveAttributes(product, attributes);

        Set<UUID> colors = new HashSet<>();
        Set<String> supers = new HashSet<>();
        List<VariationOption> attributeOptions = new ArrayList<>(attributes.values());

        //  create product variants for every given colors
        for (int i = 0; i < request.variants().size(); i++) {
            VariantInput vInput = request.variants().get(i);
            //  check for duplicate color
            if (!colors.add(vInput.colorOptionId())) {
                throw CatalogException.invalid("variants[" + i + "].colorOptionId", "This colour is added twice.");
            }
            //  create new variant
            ProductVariant variant = util.newVariant(
                    adminId,
                    product,
                    subCategory,
                    vInput,
                    "variants[" + i + "]",
                    attributeOptions,
                    number,
                    supers,
                    null,
                    new ArrayList<>()
            );
            supers.add(variant.getSuperSku());
        }
        log.info("Product created, id={}, code={}, by={}", product.getProductId(), product.getProductCode(), adminId);
        return Written.of(product.getProductId());
    }


    /**
     * Update product details
     */
    @Transactional
    public Written updateDetails(UUID productId, UpdateProductRequest request) {
        Product product = util.lock(productId);
        //  checks for update conflict
        if (request.version() != null && !request.version().equals(product.getVersion())) {
            throw new CatalogException(ErrorCode.VERSION_CONFLICT, "This product was changed by someone else. Please reload and try again.");
        }
        ProductCategory subCategory = categoryRepo.findLiveById(product.getSubCategory().getCategoryId())
                .orElseThrow();
        String name = Validators.name(
                "name",
                "Product name",
                request.name(),
                2,
                150
        );

        Map<UUID, VariationOption> attributes = resolveAttributes(subCategory, request.attributes());
        String hash = attributesHash(attributes);
        String nameKey = Text.normalizeKey(name);
        //  checks for duplicates
        if (productRepo.existsLiveStyle(subCategory.getCategoryId(), nameKey, hash, productId)) {
            throw new CatalogException(ErrorCode.DUPLICATE_PRODUCT, "Another product named '" + name + "' with these options already exists in this sub-category.");
        }

        //  update product
        applyDetails(
                product,
                name,
                request.description(),
                request.genericName(),
                request.itemWeight(),
                request.countryOfOriginId(),
                request.manufacturerId(),
                request.packerId(),
                request.podAvailable(),
                request.freeDelivery()
        );
        product.setNameKey(nameKey);
        product.setAttributesHash(hash);

        //  update product attributes
        List<ProductAttribute> old = attributeRepo.findByProduct(productId);
        attributeRepo.deleteAll(old);
        attributeRepo.flush();

        saveAttributes(product, attributes);
        productRepo.saveAndFlush(product);
        return Written.of(productId);
    }


    /**
     * Set product status (active/inactive)
     */
    @Transactional
    public Written setActive(UUID productId, boolean active) {
        Product product = util.lock(productId);
        product.setActive(active);
        return Written.of(productId);
    }


    /**
     * Delete product (soft)
     */
    @Transactional
    public Written delete(UUID productId) {
        Product product = util.lock(productId);
        product.setDeleted(true);
        product.setActive(false);
        product.setDeletedAt(LocalDateTime.now(clock));
        product.setDeleteToken(Text.newDeleteToken());
        log.info("Product soft-deleted, id={}", productId);
        return Written.of(productId);
    }


    //  ------------------------------------------------------------------ helpers

    /**
     * apply product details
     */
    private void applyDetails(Product product,
                              String name,
                              String description,
                              String genericName,
                              BigDecimal weight,
                              UUID countryId,
                              UUID manufacturerId,
                              UUID packerId,
                              Boolean pod,
                              Boolean freeDelivery) {
        //  throws if weight is -ve || greater than 1000000 || has more than 2 decimal values
        if (weight != null && (weight.signum() <= 0 || weight.compareTo(new BigDecimal("1000000")) > 0 || weight.scale() > 2)) {
            throw CatalogException.invalid("itemWeight", "Weight (in grams) must be greater than 0 with at most 2 decimals.");
        }
        //  filling product details
        product.setProductName(name);
        product.setProductDescription(Text.plainMultiline(description, 20000));
        product.setGenericName(Validators.optionalText("genericName", "Generic name", genericName, 120));
        product.setItemWeight(weight);
        product.setCountryOfOriginId(countryId);                          // existence was verified against user-service before this transaction
        product.setManufacturer(companyService.provideActiveCompany(manufacturerId, "manufacturerId"));
        product.setPacker(packerId == null ? null : companyService.provideActiveCompany(packerId, "packerId"));
        product.setPodAvailable(Boolean.TRUE.equals(pod));
        product.setFreeDelivery(Boolean.TRUE.equals(freeDelivery));
    }


    /**
     * resolve product attributes (variations other than color & size)
     * one option for every active, non-color/size variation of the sub-category
     * returns Map<variationId, option>
     */
    private Map<UUID, VariationOption> resolveAttributes(ProductCategory subCategory,
                                                         List<AttributeInput> attributeInputs) {
        //  get all available variations of sub-category
        Map<UUID, Variation> variations = subCategory.getVariations().stream()
                .filter(v -> !v.isDeleted() && v.isActive())
                .collect(Collectors.toMap(
                        Variation::getVariationId,
                        v -> v,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
        Map<UUID, UUID> chosen = new LinkedHashMap<>();         //  chosen -> Map<variationId, optionId>
        //  validate attribute inputs
        for (AttributeInput a : attributeInputs == null ? List.<AttributeInput>of() : attributeInputs) {
            if (!variations.containsKey(a.variationId())) {
                throw CatalogException.invalid("attributes", "This option does not apply to the chosen sub-category.");
            }
            if (chosen.put(a.variationId(), a.optionId()) != null) {
                throw CatalogException.invalid("attributes", "Choose only one option per variation.");
            }
        }
        //  ensures all required variations are included
        for (Variation v : variations.values()) {
            if (!chosen.containsKey(v.getVariationId())) {
                throw CatalogException.invalid("attributes", "Choose a value for " + v.getVariationName() + ".");
            }
        }

        //  fetch required options by option IDs & build a map - Map<optionId, option>
        Map<UUID, VariationOption> options = optionRepo.findLiveByIds(chosen.values()).stream()
                .collect(Collectors.toMap(VariationOption::getOptionId, o -> o));

        Map<UUID, VariationOption> result = new LinkedHashMap<>();
        //  building 'result' map with variation ID as key & corresponding option as value
        for (Map.Entry<UUID, UUID> e : chosen.entrySet()) {
            VariationOption option = options.get(e.getValue());         //  get options for every option ID in the 'chosen' map (map value)
            if (option == null || !option.getVariation().getVariationId().equals(e.getKey()) || !option.isActive()) {
                throw CatalogException.invalid("attributes", "Unknown or inactive option for " + variations.get(e.getKey()).getVariationName() + ".");
            }
            result.put(e.getKey(), option);     //  result -> Map<variationId, option>
        }
        return result;
    }


    /**
     * hash the attributes with sha-256 hashing
     * join the attributes to a single string before hashing
     */
    private String attributesHash(Map<UUID, VariationOption> attributes) {
        String joined = attributes.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> e.getKey() + ":" + e.getValue().getOptionId())
                .collect(Collectors.joining("|"));
        return Text.sha256(joined);
    }


    /**
     * save & flush product attributes.
     * attributes argument contains Map<variationId, option>
     */
    private void saveAttributes(Product product, Map<UUID, VariationOption> attributes) {
        for (VariationOption option : attributes.values()) {
            ProductAttribute attribute = new ProductAttribute();
            attribute.setProduct(product);
            attribute.setVariation(option.getVariation());
            attribute.setOption(option);
            attributeRepo.save(attribute);
        }
        attributeRepo.flush();
    }
}
