package com.harborview.member.config;

import com.harborview.member.repository.TenantRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Extracts and validates the {@code X-Tenant-Id} header on every {@code /api/**} request.
 * Sets {@link TenantContext} for the duration of the request and clears it on completion.
 */
@Component
@RequiredArgsConstructor
public class TenantInterceptor implements HandlerInterceptor {

    private static final String TENANT_HEADER = "X-Tenant-Id";

    private final TenantRepository tenantRepository;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) throws Exception {
        if (!request.getRequestURI().startsWith("/api/")) {
            return true;
        }

        String headerValue = request.getHeader(TENANT_HEADER);
        if (headerValue == null || headerValue.isBlank()) {
            rejectRequest(response, 400, "X-Tenant-Id header is required");
            return false;
        }

        Long tenantId;
        try {
            tenantId = Long.parseLong(headerValue);
        } catch (NumberFormatException e) {
            rejectRequest(response, 400, "Invalid X-Tenant-Id");
            return false;
        }

        if (!tenantRepository.existsById(tenantId)) {
            rejectRequest(response, 404, "Tenant not found");
            return false;
        }

        TenantContext.setTenantId(tenantId);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        TenantContext.clear();
    }

    private void rejectRequest(HttpServletResponse response, int status, String message)
            throws Exception {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
