package com.example.demo.config;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.repository.ProductionHouseRepository;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Hard security boundary enforcing HTTP 403 Forbidden for unauthorized direct URL and API access:
 * - Other Production Houses & Casting Companies CANNOT access investor pages or APIs (403).
 * - Only ADMIN (owner of Main PH) can access /api/admin/main-ph/** and Main PH investor operations (403).
 * - Logged-in non-authorized roles hitting /dashboards/admin.html, /dashboards/investor.html,
 *   or /dashboards/production-house.html directly receive HTTP 403 Access Denied.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 30)
public class RoleAccessBoundaryFilter extends OncePerRequestFilter {

    private final SessionAuthService sessionAuthService;
    private final ProductionHouseRepository phRepo;

    public RoleAccessBoundaryFilter(SessionAuthService sessionAuthService, ProductionHouseRepository phRepo) {
        this.sessionAuthService = sessionAuthService;
        this.phRepo = phRepo;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path == null) {
            filterChain.doFilter(request, response);
            return;
        }

        // 1. Admin Main PH API strictly requires ADMIN role (403 for all other logged-in roles)
        if (path.startsWith("/api/admin/main-ph/") || path.equals("/api/admin/main-ph")) {
            Optional<UserAccount> opt = sessionAuthService.getCurrentUser(request);
            if (opt.isEmpty()) {
                writeApiError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required.");
                return;
            }
            if (opt.get().getRole() != UserRole.ADMIN) {
                writeApiError(response, HttpServletResponse.SC_FORBIDDEN, "Access denied. Only Admin (Main Production House owner) can access this resource.");
                return;
            }
            filterChain.doFilter(request, response);
            return;
        }

        // 2. Investor endpoints strictly blocked for Other Production Houses & Casting Companies
        if (path.startsWith("/api/investor/main-ph") || path.startsWith("/api/main-ph/deals")) {
            Optional<UserAccount> opt = sessionAuthService.getCurrentUser(request);
            if (opt.isPresent()) {
                UserRole role = opt.get().getRole();
                boolean allowed = path.startsWith("/api/main-ph/deals")
                        ? (role == UserRole.INVESTOR || role == UserRole.ADMIN)
                        : (role == UserRole.INVESTOR);
                if (!allowed) {
                    writeApiError(response, HttpServletResponse.SC_FORBIDDEN,
                            "You are not authorized to access Main PH investor deal endpoints.");
                    return;
                }
            }
        }
        if (path.startsWith("/api/production-house/investor-connections")
                || path.startsWith("/api/production-house/investments")) {
            Optional<UserAccount> opt = sessionAuthService.getCurrentUser(request);
            if (opt.isPresent()) {
                UserAccount user = opt.get();
                if (user.getRole() == UserRole.ADMIN) {
                    filterChain.doFilter(request, response);
                    return;
                }
                if (user.getRole() == UserRole.PRODUCTION_HOUSE) {
                    boolean isMain = phRepo.findByUserAccountId(user.getId())
                            .map(ProductionHouse::isMainProductionHouse)
                            .orElse(false);
                    if (!isMain) {
                        writeApiError(response, HttpServletResponse.SC_FORBIDDEN,
                                "Investor features are restricted strictly to the Main Production House.");
                        return;
                    }
                } else {
                    writeApiError(response, HttpServletResponse.SC_FORBIDDEN,
                            "You are not authorized to access Production House investor endpoints.");
                    return;
                }
            }
        }

        // 3. Casting Company investment endpoints strictly blocked for non-ADMIN roles
        if (path.startsWith("/api/dashboard/investments")) {
            Optional<UserAccount> opt = sessionAuthService.getCurrentUser(request);
            if (opt.isPresent() && opt.get().getRole() != UserRole.ADMIN) {
                writeApiError(response, HttpServletResponse.SC_FORBIDDEN,
                        "Investor features are restricted strictly to the Main Production House (Admin).");
                return;
            }
        }

        // 4. Direct browser dashboard URL guards (return 403 Access Denied when wrong role is logged in)
        if (path.equals("/dashboards/admin.html")) {
            Optional<UserAccount> opt = sessionAuthService.getCurrentUser(request);
            if (opt.isPresent() && opt.get().getRole() != UserRole.ADMIN) {
                writeForbiddenHtml(response, "Admin Dashboard is restricted to Platform Admin.");
                return;
            }
        } else if (path.equals("/dashboards/investor.html")) {
            Optional<UserAccount> opt = sessionAuthService.getCurrentUser(request);
            if (opt.isPresent() && opt.get().getRole() != UserRole.INVESTOR && opt.get().getRole() != UserRole.ADMIN) {
                writeForbiddenHtml(response, "Investor Dashboard is not accessible to your role.");
                return;
            }
        } else if (path.equals("/dashboards/production-house.html")) {
            Optional<UserAccount> opt = sessionAuthService.getCurrentUser(request);
            if (opt.isPresent() && opt.get().getRole() != UserRole.PRODUCTION_HOUSE && opt.get().getRole() != UserRole.ADMIN) {
                writeForbiddenHtml(response, "Production House Dashboard is not accessible to your role.");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private void writeApiError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        String safe = message.replace("\\", "\\\\").replace("\"", "\\\"");
        response.getWriter().write("{\"error\":\"" + safe + "\",\"message\":\"" + safe + "\",\"status\":" + status + "}");
    }

    private void writeForbiddenHtml(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("text/html;charset=UTF-8");
        String safe = message.replace("<", "&lt;").replace(">", "&gt;");
        response.getWriter().write("""
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <title>403 Access Denied — Entertainment World</title>
                  <style>
                    body { margin:0; font-family:'Inter',system-ui,sans-serif; background:#F8F9FA; color:#111827; display:grid; place-items:center; min-height:100vh; padding:24px; }
                    .card { background:#fff; border:1px solid #E5E7EB; border-radius:16px; padding:36px; max-width:460px; text-align:center; box-shadow:0 4px 16px rgba(17,24,39,0.08); }
                    h1 { margin:0 0 8px; color:#8B1A1A; font-size:2rem; }
                    p { margin:0 0 20px; color:#4B5563; line-height:1.5; }
                    a { display:inline-block; padding:10px 18px; border-radius:9px; background:#8B1A1A; color:#fff; text-decoration:none; font-weight:600; font-size:0.9rem; }
                  </style>
                </head>
                <body>
                  <div class="card">
                    <h1>403 — Access Denied</h1>
                    <p>%s</p>
                    <a href="/">Return to Home</a>
                  </div>
                </body>
                </html>
                """.formatted(safe));
    }
}
