package com.menzo.Product_Service.product.service;

import com.menzo.Product_Service.global.config.CatalogProperties;
import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.dto.ImageDtos.ImageResponse;
import com.menzo.Product_Service.product.dto.product.response.admin.*;
import com.menzo.Product_Service.product.dto.product.response.admin.ProductAdminResponses.ItemResponse;
import com.menzo.Product_Service.product.dto.product.response.admin.ProductAdminResponses.VariantResponse;
import com.menzo.Product_Service.product.dto.product.response.admin.ProductAdminResponses.AttributeResponse;
import com.menzo.Product_Service.product.dto.product.response.customer.ProductCustomerResponses.PublicImage;
import com.menzo.Product_Service.product.dto.product.response.customer.ProductCustomerResponses.PublicAttribute;
import com.menzo.Product_Service.product.dto.product.response.customer.ProductCustomerResponses.PublicSize;
import com.menzo.Product_Service.product.dto.product.response.customer.ProductCustomerResponses.PublicVariant;
import com.menzo.Product_Service.product.dto.product.response.customer.ProductCustomerResponses.PublicProductDetail;
import com.menzo.Product_Service.product.entity.category.ProductCategory;
import com.menzo.Product_Service.product.entity.product.*;
import com.menzo.Product_Service.repository.product.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Product details for,
 * - admins (everything, with readiness)
 * - customers (only what is visible)
 */
@Service
@RequiredArgsConstructor
public class ProductViewService {

    private final ProductRepository productRepo;
    private final VariantRepository variantRepo;
    private final ItemRepository itemRepo;
    private final ImageRepository imageRepo;
    private final AttributeRepository attributeRepo;
    private final ReadinessChecker readiness;
    private final CountryGateway countries;
    private final CatalogProperties props;


    // ------------------------------------------------------------------ admin

    /**
     * Provide product details by product ID for admin
     */
    @Transactional(readOnly = true)
    public AdminProductDetail adminDetail(UUID productId) {
        Product product = productRepo.findLiveById(productId)
                .orElseThrow(() -> new CatalogException(ErrorCode.PRODUCT_NOT_FOUND, "Product not found."));
        List<ProductVariant> variants = variantRepo.findLiveByProduct(productId);
        List<UUID> variantIds = variants.stream()
                .map(ProductVariant::getVariantId)
                .toList();

        //  fetch product items for every product variant
        Map<UUID, List<ProductItem>> itemMap = variantIds.isEmpty()
                ? Map.of()
                : itemRepo.findLiveByVariants(variantIds).stream().collect(Collectors.groupingBy(i -> i.getVariant().getVariantId()));
        //  fetch product images for every product variant
        Map<UUID, List<ProductImage>> imgMap = variantIds.isEmpty()
                ? Map.of()
                : imageRepo.findByVariants(variantIds).stream().collect(Collectors.groupingBy(i -> i.getVariant().getVariantId()));

        //  build variant response for every variant
        List<VariantResponse> variantResponses = variants.stream()
                .map(v -> new VariantResponse(
                        v.getVariantId(),
                        v.getSuperSku(),
                        new ColorBrief(v.getColor().getOptionId(), v.getColor().getOptionValue(), v.getColor().getCode(), v.getColor().getHexCode()),
                        v.isActive(),
                        imgMap.getOrDefault(v.getVariantId(), List.of()).stream()
                                .sorted(Comparator.comparingInt(ProductImage::getImageOrder))
                                .map(i -> new ImageResponse(
                                        i.getProductImageId(),
                                        i.getImageUrl(),
                                        i.getThumbUrl(),
                                        i.getImageOrder(),
                                        i.isPrimaryImage(),
                                        i.getWidth(),
                                        i.getHeight())
                                ).toList(),
                        itemMap.getOrDefault(v.getVariantId(), List.of()).stream()
                                .sorted(Comparator.comparingInt(i -> i.getSize().getSortOrder()))
                                .map(i -> new ItemResponse(
                                        i.getItemId(),
                                        i.getSku(),
                                        new SizeBrief(i.getSize().getOptionId(), i.getSize().getOptionValue(), i.getSize().getCode()),
                                        i.getQtyInStock(),
                                        i.getSellingPrice(),
                                        i.getMrp(),
                                        i.getMinSellingPrice(),
                                        discount(i),
                                        i.isActive(),
                                        i.getVersion())
                                ).toList(),
                        v.getCreatedAt()))
                .toList();

        //  build attribute responses for product
        List<AttributeResponse> attributeResponses = attributeRepo.findByProduct(productId).stream()
                .map(a -> new AttributeResponse(
                        a.getVariation().getVariationId(),
                        a.getVariation().getVariationName(),
                        a.getOption().getOptionId(),
                        a.getOption().getOptionValue(),
                        a.getOption().getCode()))
                .sorted(Comparator.comparing(AttributeResponse::variationName))
                .toList();

        //  fetch sub-category of product
        ProductCategory subCategory = product.getSubCategory();
        //  fetch country of product
        String country = product.getCountryOfOriginId() == null
                ? null
                : countries.namesQuietly(List.of(product.getCountryOfOriginId())).get(product.getCountryOfOriginId());

        //  build & return product detail response for admin
        return new AdminProductDetail(
                product.getProductId(),
                product.getProductCode(),
                product.getProductName(),
                product.getProductDescription(),
                product.getGenericName(),
                product.getItemWeight(),
                new Named(subCategory.getParentCategory().getCategoryId(), subCategory.getParentCategory().getCategoryName()),
                new Named(subCategory.getCategoryId(), subCategory.getCategoryName()),
                new Named(product.getCountryOfOriginId(), country),
                brief(product.getManufacturer()),
                brief(product.getPacker()),
                product.isPodAvailable(),
                product.isFreeDelivery(),
                product.isActive(),
                product.getApprovalStatus().name(),
                product.getRejectionReason(),
                product.getSubmittedBy(),
                product.getReviewedBy(),
                product.getReviewedAt(),
                attributeResponses,
                variantResponses,
                readiness.check(productId),
                product.getVersion(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }


    // ------------------------------------------------------------------ customer

    /**
     * Provide product details by product ID for customer
     * Visible:
     * - approved
     * - active
     * - live (not deleted)
     * - active sub-category
     * - at least one active color, with an active size
     */
    @Transactional(readOnly = true)
    public PublicProductDetail publicDetail(UUID productId) {
        Product product = productRepo.findVisibleById(productId)
                .orElseThrow(() -> new CatalogException(ErrorCode.PRODUCT_NOT_FOUND, "Product not found."));
        List<ProductVariant> variants = variantRepo.findLiveByProduct(productId).stream()
                .filter(ProductVariant::isActive)
                .toList();
        List<UUID> variantIds = variants.stream()
                .map(ProductVariant::getVariantId)
                .toList();

        //  getting product items for every product variant
        Map<UUID, List<ProductItem>> itemMap = variantIds.isEmpty()
                ? Map.of()
                : itemRepo.findLiveByVariants(variantIds).stream()
                .filter(ProductItem::isActive)
                .collect(Collectors.groupingBy(i -> i.getVariant().getVariantId()));
        //  getting product images for every product variant
        Map<UUID, List<ProductImage>> imgMap = variantIds.isEmpty()
                ? Map.of()
                : imageRepo.findByVariants(variantIds).stream()
                .collect(Collectors.groupingBy(i -> i.getVariant().getVariantId()));

        //  building product variant details for every variant
        List<PublicVariant> out = new ArrayList<>();
        for (ProductVariant variant : variants) {
            //  sorting the product items list, using sort order of the size option
            List<ProductItem> items = itemMap.getOrDefault(variant.getVariantId(), List.of()).stream()
                    .sorted(Comparator.comparingInt(i -> i.getSize().getSortOrder()))
                    .toList();
            if (items.isEmpty()) {
                continue;
            }
            //  building public sizes
            List<PublicSize> sizes = items.stream()
                    .map(i -> new PublicSize(
                            i.getItemId(),
                            i.getSku(),
                            i.getSize().getOptionId(),
                            i.getSize().getOptionValue(),
                            i.getSellingPrice(),
                            i.getMrp(),
                            discount(i),
                            i.getQtyInStock() > 0,
                            stockLeft(i.getQtyInStock())))
                    .toList();

            //  sorting product images
            List<PublicImage> images = imgMap.getOrDefault(variant.getVariantId(), List.of()).stream()
                    .sorted(Comparator.comparingInt(ProductImage::getImageOrder))
                    .map(i -> new PublicImage(
                            i.getImageUrl(),
                            i.getThumbUrl(),
                            i.getImageOrder(),
                            i.isPrimaryImage()))
                    .toList();
            //  get min selling price
            BigDecimal min = items.stream()
                    .map(ProductItem::getSellingPrice)
                    .min(Comparator.naturalOrder())
                    .orElse(BigDecimal.ZERO);
            out.add(new PublicVariant(
                    variant.getSuperSku(),
                    variant.getColor().getOptionId(),
                    variant.getColor().getOptionValue(),
                    variant.getColor().getHexCode(),
                    images,
                    sizes,
                    min,
                    items.stream().anyMatch(i -> i.getQtyInStock() > 0)
            ));
        }

        if (out.isEmpty()) {
            throw new CatalogException(ErrorCode.PRODUCT_NOT_FOUND, "Product not found.");
        }
        //  get public attributes of the product
        List<PublicAttribute> attrs = attributeRepo.findByProduct(productId).stream()
                .map(a -> new PublicAttribute(a.getVariation().getVariationName(), a.getOption().getOptionValue()))
                .sorted(Comparator.comparing(PublicAttribute::name))
                .toList();

        BigDecimal min = out.stream()
                .map(PublicVariant::minPrice)
                .min(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
        BigDecimal max = out.stream()
                .flatMap(v -> v.sizes().stream())
                .map(PublicSize::sellingPrice)
                .max(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);

        //  get sub-category details
        ProductCategory subCategory = product.getSubCategory();
        //  get country details
        String country = product.getCountryOfOriginId() == null
                ? null
                : countries.namesQuietly(List.of(product.getCountryOfOriginId())).get(product.getCountryOfOriginId());
        PublicVariant first = out.stream()
                .filter(PublicVariant::inStock)
                .findFirst()
                .orElse(out.get(0));

        //  build & return product detail response for customer
        return new PublicProductDetail(
                product.getProductId(),
                product.getProductCode(),
                product.getProductName(),
                product.getProductDescription(),
                product.getGenericName(),
                product.getItemWeight(),
                new Named(subCategory.getParentCategory().getCategoryId(), subCategory.getParentCategory().getCategoryName()),
                new Named(subCategory.getCategoryId(), subCategory.getCategoryName()),
                attrs,
                country,
                brief(product.getManufacturer()),
                brief(product.getPacker()),
                product.isPodAvailable(),
                product.isFreeDelivery(),
                first.superSku(),
                min,
                max,
                out.stream().anyMatch(PublicVariant::inStock),
                out
        );
    }


    // ------------------------------------------------------------------ helpers

    /**
     * provide company details in brief
     */
    private CompanyBrief brief(Company company) {
        return company == null
                ? null
                : new CompanyBrief(company.getCompanyId(), company.getCompanyName(), company.getAddress());
    }


    /**
     * provide discount
     */
    //  TODO: work on discount further
    static int discount(ProductItem item) {
        if (item.getMrp() == null || item.getMrp().signum() <= 0) {
            return 0;
        }
        return item.getMrp()
                .subtract(item.getSellingPrice())
                .multiply(BigDecimal.valueOf(100))
                .divide(item.getMrp(), 0, RoundingMode.FLOOR)
                .intValue();
    }


    /**
     * provides stock left:
     * - returns exact stock only when it is lower than threshold
     * - returns null otherwise
     */
    private Integer stockLeft(int qty) {
        return qty > 0 && qty <= props.lowStockThreshold()
                ? qty
                : null;
    }
}
