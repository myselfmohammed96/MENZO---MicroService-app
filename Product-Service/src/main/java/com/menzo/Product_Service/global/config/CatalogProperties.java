package com.menzo.Product_Service.global.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

import java.nio.file.Path;
import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "app.catalog")
public record CatalogProperties(
        /** Header set by admin-service (never by browsers: product-service /internal/** is not routed publicly). */
        @DefaultValue("X-Admin-Id")
        String adminIdHeader,

        @DefaultValue("true")
        boolean allowSelfApproval,

        @DefaultValue("30")
        @Min(1)
        int maxVariantsPerProduct,

        @DefaultValue("20")
        @Min(1)
        int maxSizesPerVariant,

        @DefaultValue("3")
        @Min(1)
        int minImagesPerVariant,

        @DefaultValue("9")
        @Min(1)
        int maxImagesPerVariant,

        /** Public listing shows the exact remaining stock only at or below this number. */
        @DefaultValue("5")
        @Min(0)
        int lowStockThreshold,

        @DefaultValue("20")
        @Min(1)
        int maxDraftsPerAdmin,

        @DefaultValue("200KB")
        DataSize maxDraftSize,

        @DefaultValue("60d")
        Duration draftTtl,

        @DefaultValue("14d")
        Duration stagedImageTtl,

        @DefaultValue("100")
        @Min(1)
        int maxStagedImagesPerAdmin,

        @DefaultValue("10m")
        Duration countryCacheTtl,

        @DefaultValue("./uploads/products")
        Path storageDir,

        @DefaultValue("/uploads/products")
        String publicUrlPrefix,

        @DefaultValue("5MB")
        DataSize maxImageSize,

        @DefaultValue("400")
        int minImageSide,

        @DefaultValue("4096")
        int maxImageSide,

        @DefaultValue("16000000")
        long maxImagePixels,

        @DefaultValue("1600")
        int imageMaxSide,

        @DefaultValue("360")
        int thumbMaxSide,

        @DefaultValue("0.88")
        float jpegQuality
) {
}
