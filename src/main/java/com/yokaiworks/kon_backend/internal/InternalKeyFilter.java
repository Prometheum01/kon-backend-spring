package com.yokaiworks.kon_backend.internal;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * /api/internal/** endpoint'lerini korur.
 * X-Internal-Key header'ı env'deki INTERNAL_API_KEY ile eşleşmeli.
 * Eşleşmezse 403 döner.
 */
@Slf4j
@Component
public class InternalKeyFilter extends OncePerRequestFilter {
    private static final String HEADER = "X-Internal-Key";
    private static final String INTERNAL_PATH = "/api/internal/";

    @Value("${internal.api-key}")
    private String internalApiKey;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        if (!request.getRequestURI().startsWith(INTERNAL_PATH)) {
            filterChain.doFilter(request, response);
            return;
        }

        String providedKey = request.getHeader(HEADER);

        if (providedKey == null || !providedKey.equals(internalApiKey)) {
            log.warn("[Internal] Geçersiz API key: URI={} IP={}",
                    request.getRequestURI(), request.getRemoteAddr());
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Geçersiz internal API key");
            return;
        }

        filterChain.doFilter(request, response);
    }
}