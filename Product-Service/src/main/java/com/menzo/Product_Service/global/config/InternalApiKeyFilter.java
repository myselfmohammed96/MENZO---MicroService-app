package com.menzo.Product_Service.global.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** /internal/** needs the shared X-Internal-Key (same value as in user-service / admin-service). Constant-time compare. */
@Component
public class InternalApiKeyFilter extends OncePerRequestFilter {

    private final byte[] expected;


    public InternalApiKeyFilter(@Value("${app.internal.api-key}") String apiKey) {
        if (apiKey == null || apiKey.length() < 32) {
            throw new IllegalStateException("app.internal.api-key must be at least 32 characters");
        }
        this.expected = apiKey.getBytes(StandardCharsets.UTF_8);
    }


    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI()
                .startsWith("/internal/");
    }


    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain)
            throws ServletException, IOException {
        String provided = request.getHeader("X-Internal-Key");
        boolean ok = provided != null && MessageDigest.isEqual(expected, provided.getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.getWriter().write("{\"success\":false,\"code\":\"FORBIDDEN\",\"message\":\"Forbidden.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
