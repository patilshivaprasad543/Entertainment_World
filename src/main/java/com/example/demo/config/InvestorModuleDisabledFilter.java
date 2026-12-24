package com.example.demo.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Safely disables all Investor & Fundraising routes without deleting
 * database tables, entities, or existing records.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class InvestorModuleDisabledFilter extends OncePerRequestFilter {

    private static final List<String> BLOCKED_PREFIXES = List.of(
            "/api/auth/investors",
            "/api/investor",
            "/api/production-house/investments",
            "/api/dashboard/investments",
            "/investor-login.html",
            "/dashboards/investor.html"
    );

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path != null) {
            for (String prefix : BLOCKED_PREFIXES) {
                if (path.equals(prefix) || path.startsWith(prefix + "/")) {
                    if (path.startsWith("/api/")) {
                        response.setStatus(HttpServletResponse.SC_GONE);
                        response.setContentType("application/json;charset=UTF-8");
                        response.getWriter().write("{\"error\":\"Investor module has been disabled.\"}");
                    } else {
                        response.sendRedirect("/");
                    }
                    return;
                }
            }
        }
        filterChain.doFilter(request, response);
    }
}
