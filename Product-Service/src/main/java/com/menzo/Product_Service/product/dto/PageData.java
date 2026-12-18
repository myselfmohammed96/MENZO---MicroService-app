package com.menzo.Product_Service.product.dto;

import java.util.List;

public record PageData<T>(
        List<T> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {

    public static <T> PageData<T> of(List<T> items, int page, int size, long totalItems) {
        return new PageData<>(
                items,
                page,
                size,
                totalItems,
                size == 0 ? 0 : (int) Math.ceil((double) totalItems / size)
        );
    }

    public static int normalizeSize(Integer size, int defaultSize, int maxSize) {
        return size == null
                ? defaultSize
                : Math.max(1, Math.min(size, maxSize));
    }

    public static int normalizePage(Integer page) {
        return page == null
                ? 0
                : Math.max(0, page);
    }
}
