package com.menzo.Product_Service.global.config;

import com.menzo.Product_Service.discount.DiscountMath.Strategy;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;

import java.math.BigDecimal;
import java.time.Duration;

/** app.commerce.* (product-service side of the shop) */
@ConfigurationProperties(prefix = "app.commerce")
public record CommerceProperties(
        Discount discount,
        Stock stock,
        Review review
) {
    public record Discount(
            /** no discount may take the price below MRP x (1 - this %) - the seller's hard floor when the item has no minimum price */
            @DefaultValue("70")
            BigDecimal maxPercentOfMrp,

            /** largest percentage an admin may enter for a PERCENT discount */
            @DefaultValue("80")
            BigDecimal maxPercentValue,

            @DefaultValue("MOST_SPECIFIC")
            Strategy strategy,

            @DefaultValue("15s")
            Duration cacheTtl,

            @DefaultValue("500")
            int maxLiveDiscounts,

            @DefaultValue("200")
            int maxTargetsPerDiscount
    ) {
    }

    public record Stock(
            @DefaultValue("30m")
            Duration reservationTtl
    ) {
    }

    public record Review(
            @DefaultValue("5")
            int maxImages,

            @DefaultValue("5MB")
            DataSize maxImageSize,

            @DefaultValue("2000")
            int maxTextLength,

            @DefaultValue("365d")
            Duration reviewWindow,

            @DefaultValue("./uploads/reviews")
            String storageDir,

            @DefaultValue("/uploads/reviews")
            String publicUrlPrefix
    ) {
    }

    @Configuration
    @EnableConfigurationProperties(CommerceProperties.class)
    static class Registration {
    }
}
