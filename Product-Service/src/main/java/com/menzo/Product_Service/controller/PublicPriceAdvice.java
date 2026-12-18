package com.menzo.Product_Service.controller;

import com.example.productservice.catalog.common.CatalogApiResponse;
import com.example.productservice.catalog.controller.PublicCatalogController;
import com.example.productservice.catalog.dto.ProductDtos.*;
import com.example.productservice.commerce.service.PublicPriceService;
import com.example.productservice.commerce.service.PublicPriceService.Offer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.math.BigDecimal;
import java.util.*;

/**
 * Puts discounted prices into the public catalog responses without touching the catalog classes.
 * If anything goes wrong the original (undiscounted) response is returned - a pricing hiccup must never break browsing.
 * Known limit: the price filter and price sort of the list API still work on base selling prices.
 */
@Slf4j
@RestControllerAdvice(assignableTypes = PublicCatalogController.class)
@RequiredArgsConstructor
public class PublicPriceAdvice implements ResponseBodyAdvice<Object> {

    private final PublicPriceService prices;

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType contentType, Class<? extends HttpMessageConverter<?>> converterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        if (!(body instanceof CatalogApiResponse<?> env) || env.data() == null) {
            return body;
        }
        try {
            Object data = env.data();
            if (data instanceof PublicProductDetail d) {
                return with(env, detail(d));
            }
            if (data instanceof PublicProductPage p) {
                return with(env, page(p));
            }
        } catch (RuntimeException e) {
            log.warn("Could not apply discounts to a public response; returning base prices", e);
        }
        return body;
    }

    private static <T> CatalogApiResponse<T> with(CatalogApiResponse<?> env, T data) {
        return new CatalogApiResponse<>(env.success(), env.code(), env.message(), data, env.errors(), env.timestamp());
    }

    private PublicProductDetail detail(PublicProductDetail d) {
        Map<UUID, Offer> byItem = new HashMap<>();
        prices.offers(d.productId()).forEach(o -> byItem.put(o.itemId(), o));
        List<PublicVariant> variants = new ArrayList<>();
        BigDecimal min = null, max = null;
        for (PublicVariant v : d.variants()) {
            List<PublicSize> sizes = new ArrayList<>();
            BigDecimal vMin = null;
            for (PublicSize s : v.sizes()) {
                Offer o = byItem.get(s.itemId());
                PublicSize ns = o == null ? s : new PublicSize(s.itemId(), s.sku(), s.sizeOptionId(), s.size(), o.unitPrice(), s.mrp(), o.percentOff(), s.inStock(), s.stockLeft());
                sizes.add(ns);
                vMin = vMin == null || ns.sellingPrice().compareTo(vMin) < 0 ? ns.sellingPrice() : vMin;
                min = min == null || ns.sellingPrice().compareTo(min) < 0 ? ns.sellingPrice() : min;
                max = max == null || ns.sellingPrice().compareTo(max) > 0 ? ns.sellingPrice() : max;
            }
            variants.add(new PublicVariant(v.superSku(), v.colorOptionId(), v.color(), v.hexCode(), v.images(), sizes, vMin == null ? v.minPrice() : vMin, v.inStock()));
        }
        return new PublicProductDetail(d.productId(), d.productCode(), d.name(), d.description(), d.genericName(), d.itemWeight(), d.category(), d.subCategory(),
                d.attributes(), d.countryOfOrigin(), d.manufacturer(), d.packer(), d.podAvailable(), d.freeDelivery(), d.defaultSuperSku(),
                min == null ? d.minPrice() : min, max == null ? d.maxPrice() : max, d.inStock(), variants);
    }

    private PublicProductPage page(PublicProductPage p) {
        Map<UUID, List<Offer>> offers = prices.offersByProduct(p.items().stream().map(PublicProductRow::productId).toList());
        List<PublicProductRow> rows = new ArrayList<>();
        for (PublicProductRow r : p.items()) {
            List<Offer> list = offers.get(r.productId());
            if (list == null || list.isEmpty()) {
                rows.add(r);
                continue;
            }
            BigDecimal min = list.stream().map(Offer::unitPrice).min(Comparator.naturalOrder()).orElse(r.minPrice());
            BigDecimal max = list.stream().map(Offer::unitPrice).max(Comparator.naturalOrder()).orElse(r.maxPrice());
            int off = list.stream().mapToInt(Offer::percentOff).max().orElse(r.maxDiscountPercent());
            rows.add(new PublicProductRow(r.productId(), r.productName(), r.productCode(), r.subCategoryName(), r.categoryName(), min, max, off, r.inStock(), r.stockLeft(),
                    r.iconImage(), r.defaultSuperSku(), r.colors()));
        }
        return new PublicProductPage(rows, p.page(), p.size(), p.totalItems(), p.totalPages());
    }
}
