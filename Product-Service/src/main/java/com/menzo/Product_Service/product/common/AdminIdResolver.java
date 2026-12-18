package com.menzo.Product_Service.product.common;

import com.menzo.Product_Service.global.config.CatalogProperties;
import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class AdminIdResolver {

    private final CatalogProperties properties;


    /**
     * Resolve & provide admin caller's ID from request header
     */
    public UUID resolve(HttpServletRequest request) {
        String IdHeader = request.getHeader(properties.adminIdHeader());
        try {
            if (IdHeader != null && !IdHeader.isBlank()) {
                return UUID.fromString(IdHeader.trim());
            }
        } catch (IllegalArgumentException ignored) {
            // fall through
        }
        throw new CatalogException(ErrorCode.UNAUTHENTICATED, "Admin identity is missing.");
    }
}
