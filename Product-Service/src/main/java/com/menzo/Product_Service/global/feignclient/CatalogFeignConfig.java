package com.menzo.Product_Service.global.feignclient;

import feign.RequestInterceptor;
import feign.Retryer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;

/** Not @Configuration on purpose: scoped to CountryClient. Reads are retried by the caller's own logic, never silently. */
public class CatalogFeignConfig {

    @Bean
    public Retryer catalogRetryer() {
        return Retryer.NEVER_RETRY;
    }

    @Bean
    public RequestInterceptor catalogInternalKeyInterceptor(@Value("${app.internal.api-key}") String apiKey) {
        return template -> template.header("X-Internal-Key", apiKey);
    }
}
