package com.menzo.Product_Service.global.config;

import com.menzo.Product_Service.review.ReviewImageStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Serves review photos (or put the folder behind your CDN / reverse proxy and drop this). */
@Configuration
@RequiredArgsConstructor
public class ReviewWebConfig implements WebMvcConfigurer {

    private final ReviewImageStorage storage;


    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler(storage.publicPrefix() + "/**")
                .addResourceLocations("file:" + storage.root() + "/")
                .setCachePeriod(3600);
    }
}
