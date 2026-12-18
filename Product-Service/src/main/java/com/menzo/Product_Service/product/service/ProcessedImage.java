package com.menzo.Product_Service.product.service;

/**
 * Record used for uploaded image which passed all checks
 * main -> full-size image bytes
 * thumb -> thumbnail image bytes
 * (for WebP: no thumbnail, full-size image is used)
 */
public record ProcessedImage(
        byte[] main,
        byte[] thumb,
        String extension,
        int width,
        int height,
        String sha256
) {
}
