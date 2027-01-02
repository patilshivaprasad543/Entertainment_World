package com.example.demo.service;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Server-side HttpSession authorization helper.
 * Never trusts role or user IDs supplied by browser headers or parameters.
 */
@Service
public class SessionAuthService {

    public static final String SESSION_USER_ID = "EW_USER_ID";
    public static final String SESSION_USER_ROLE = "EW_USER_ROLE";
    public static final String SESSION_ROLE_PREFIX = "EW_USER_ID_";
    public static final String HEADER_PORTAL_ROLE = "X-EW-Portal-Role";

    private final UserAccountRepository userAccountRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.service.WorkspaceJwtService workspaceJwtService;

    public SessionAuthService(UserAccountRepository userAccountRepository) {
        this.userAccountRepository = userAccountRepository;
    }

    public void establishSession(HttpServletRequest request, UserAccount user) {
        HttpSession session = request.getSession(true);
        session.setAttribute(SESSION_USER_ID, user.getId());
        session.setAttribute(SESSION_USER_ROLE, user.getRole().name());
        session.setAttribute(SESSION_ROLE_PREFIX + user.getRole().name(), user.getId());
    }

    public void clearSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return;
        }
        List<UserRole> hintRoles = resolvePortalHintRoles(request);
        if (hintRoles.isEmpty()) {
            session.invalidate();
            return;
        }
        for (UserRole role : hintRoles) {
            session.removeAttribute(SESSION_ROLE_PREFIX + role.name());
        }
        Object currentRoleObj = session.getAttribute(SESSION_USER_ROLE);
        boolean clearedCurrent = currentRoleObj != null
                && hintRoles.stream().anyMatch(r -> r.name().equalsIgnoreCase(String.valueOf(currentRoleObj)));
        UserRole promotedRole = null;
        Long promotedId = null;
        for (UserRole r : UserRole.values()) {
            Object idObj = session.getAttribute(SESSION_ROLE_PREFIX + r.name());
            if (idObj instanceof Number n) {
                promotedRole = r;
                promotedId = n.longValue();
                break;
            }
        }
        if (promotedRole == null) {
            if (session.getAttribute("EW_CASTING_PORTAL_ROLE") == null) {
                session.invalidate();
            } else {
                session.removeAttribute(SESSION_USER_ID);
                session.removeAttribute(SESSION_USER_ROLE);
            }
            return;
        }
        if (clearedCurrent || session.getAttribute(SESSION_USER_ID) == null) {
            session.setAttribute(SESSION_USER_ID, promotedId);
            session.setAttribute(SESSION_USER_ROLE, promotedRole.name());
        }
    }

    public java.util.Optional<UserAccount> getCurrentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        List<UserRole> hintRoles = resolvePortalHintRoles(request);
        if (!hintRoles.isEmpty()) {
            if (session != null) {
                UserAccount hinted = findSessionUserForRoles(session, hintRoles, false);
                if (hinted != null) {
                    return Optional.of(hinted);
                }
                if (hintRoles.contains(UserRole.PRODUCTION_HOUSE)) {
                    UserAccount adminFallback = findSessionUserForRoles(session, List.of(UserRole.ADMIN), false);
                    if (adminFallback != null) {
                        return Optional.of(adminFallback);
                    }
                }
            }
            return resolveBearerUser(request).filter(u -> hintRoles.contains(u.getRole()));
        }
        if (session != null && session.getAttribute(SESSION_USER_ID) != null) {
            Long userId = (Long) session.getAttribute(SESSION_USER_ID);
            return userAccountRepository.findById(userId).filter(u -> !u.isSuspended());
        }
        return resolveBearerUser(request);
    }

    private java.util.Optional<UserAccount> resolveBearerUser(HttpServletRequest request) {
        if (workspaceJwtService == null || request == null) return java.util.Optional.empty();
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) return java.util.Optional.empty();
        return workspaceJwtService.parseUserId(auth.substring(7))
                .flatMap(userAccountRepository::findById)
                .filter(u -> !u.isSuspended());
    }

    public UserAccount requireUser(HttpServletRequest request, UserRole... allowedRoles) {
        HttpSession session = request.getSession(false);
        List<UserRole> hintRoles = resolvePortalHintRoles(request);
        if (session == null) {
            UserAccount bearerUser = resolveBearerUser(request).orElse(null);
            if (bearerUser != null && (hintRoles.isEmpty() || hintRoles.contains(bearerUser.getRole()))) {
                if (allowedRoles != null && allowedRoles.length > 0 && Arrays.stream(allowedRoles).noneMatch(r -> r == bearerUser.getRole())) {
                    validateUserStatus(bearerUser);
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied for role: " + bearerUser.getRole().getDisplayName());
                }
                return validateUserStatus(bearerUser);
            }
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in first.");
        }

        if (allowedRoles != null && allowedRoles.length > 0) {
            if (!hintRoles.isEmpty()) {
                if (hintRoles.contains(UserRole.PRODUCTION_HOUSE) && Arrays.stream(allowedRoles).anyMatch(r -> r == UserRole.ADMIN)) {
                    UserAccount adminFallback = findSessionUserForRoles(session, List.of(UserRole.ADMIN), true);
                    if (adminFallback != null) {
                        return validateUserStatus(adminFallback);
                    }
                }
                List<UserRole> effectiveAllowed = Arrays.stream(allowedRoles)
                        .filter(hintRoles::contains)
                        .distinct()
                        .toList();
                if (!effectiveAllowed.isEmpty()) {
                    UserAccount hinted = findSessionUserForRoles(session, effectiveAllowed, true);
                    if (hinted != null) {
                        return validateUserStatus(hinted);
                    }
                    UserAccount bearer = resolveBearerUser(request).orElse(null);
                    if (bearer != null && effectiveAllowed.contains(bearer.getRole())) {
                        return validateUserStatus(bearer);
                    }
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in first.");
                }
                UserAccount hintedOther = findSessionUserForRoles(session, hintRoles, true);
                if (hintedOther != null) {
                    validateUserStatus(hintedOther);
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied for role: " + hintedOther.getRole().getDisplayName());
                }
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in first.");
            }

            Long activeId = (Long) session.getAttribute(SESSION_USER_ID);
            UserAccount activeUser = activeId != null ? userAccountRepository.findById(activeId).orElse(null) : null;

            if (activeUser != null && Arrays.stream(allowedRoles).anyMatch(r -> r == activeUser.getRole())) {
                return validateUserStatus(activeUser);
            }
            for (UserRole role : allowedRoles) {
                Object roleIdObj = session.getAttribute(SESSION_ROLE_PREFIX + role.name());
                if (roleIdObj instanceof Number roleNum) {
                    UserAccount roleUser = userAccountRepository.findById(roleNum.longValue()).orElse(null);
                    if (roleUser != null && roleUser.getRole() == role) {
                        return validateUserStatus(roleUser);
                    }
                }
            }
            UserAccount bearer = resolveBearerUser(request).orElse(null);
            if (bearer != null) {
                if (Arrays.stream(allowedRoles).anyMatch(r -> r == bearer.getRole())) {
                    return validateUserStatus(bearer);
                }
                validateUserStatus(bearer);
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied for role: " + bearer.getRole().getDisplayName());
            }
            if (activeUser == null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in first.");
            }
            validateUserStatus(activeUser);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied for role: " + activeUser.getRole().getDisplayName());
        }

        if (!hintRoles.isEmpty()) {
            UserAccount hinted = findSessionUserForRoles(session, hintRoles, true);
            if (hinted != null) {
                return validateUserStatus(hinted);
            }
            if (hintRoles.contains(UserRole.PRODUCTION_HOUSE)) {
                UserAccount adminFallback = findSessionUserForRoles(session, List.of(UserRole.ADMIN), true);
                if (adminFallback != null) {
                    return validateUserStatus(adminFallback);
                }
            }
            UserAccount bearer = resolveBearerUser(request).orElse(null);
            if (bearer != null && hintRoles.contains(bearer.getRole())) {
                return validateUserStatus(bearer);
            }
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in first.");
        }

        Long activeId = (Long) session.getAttribute(SESSION_USER_ID);
        UserAccount activeUser = activeId != null ? userAccountRepository.findById(activeId).orElse(null) : null;
        if (activeUser == null) {
            UserAccount bearer = resolveBearerUser(request).orElse(null);
            if (bearer != null) {
                return validateUserStatus(bearer);
            }
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, activeId == null ? "Please sign in first." : "Session is no longer valid.");
        }
        return validateUserStatus(activeUser);
    }

    public List<UserRole> resolvePortalHintRoles(HttpServletRequest request) {
        if (request == null) return List.of();
        String header = request.getHeader(HEADER_PORTAL_ROLE);
        if (header != null && !header.isBlank()) {
            List<UserRole> parsed = parsePortalRoleTokens(header);
            if (!parsed.isEmpty()) return parsed;
        }
        String query = request.getQueryString();
        if (query != null && !query.isBlank()) {
            String portalParam = extractQueryParam(query, "portal");
            if (portalParam != null && !portalParam.isBlank()) {
                List<UserRole> parsed = parsePortalRoleTokens(portalParam);
                if (!parsed.isEmpty()) return parsed;
            }
        }
        String referer = request.getHeader("Referer");
        if (referer != null && !referer.isBlank()) {
            return resolveRolesFromReferer(referer);
        }
        return List.of();
    }

    private UserAccount findSessionUserForRoles(HttpSession session, List<UserRole> roles, boolean includeSuspended) {
        if (session == null || roles == null || roles.isEmpty()) return null;
        Object activeObj = session.getAttribute(SESSION_USER_ID);
        if (activeObj instanceof Number activeNum) {
            UserAccount activeUser = userAccountRepository.findById(activeNum.longValue()).orElse(null);
            if (activeUser != null && roles.contains(activeUser.getRole())
                    && (includeSuspended || !activeUser.isSuspended())) {
                return activeUser;
            }
        }
        for (UserRole role : roles) {
            Object roleIdObj = session.getAttribute(SESSION_ROLE_PREFIX + role.name());
            if (roleIdObj instanceof Number roleNum) {
                UserAccount roleUser = userAccountRepository.findById(roleNum.longValue()).orElse(null);
                if (roleUser != null && roleUser.getRole() == role
                        && (includeSuspended || !roleUser.isSuspended())) {
                    return roleUser;
                }
            }
        }
        return null;
    }

    private static List<UserRole> parsePortalRoleTokens(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        Set<UserRole> out = new LinkedHashSet<>();
        for (String token : raw.split(",")) {
            String norm = token.trim().toUpperCase(Locale.ROOT);
            if (norm.isEmpty()) continue;
            switch (norm) {
                case "PRO" -> {
                    out.add(UserRole.ACTOR);
                    out.add(UserRole.INFLUENCER);
                }
                case "UNIFIED" -> {
                    out.add(UserRole.ACTOR);
                    out.add(UserRole.INFLUENCER);
                    out.add(UserRole.USER);
                }
                default -> {
                    try {
                        out.add(UserRole.valueOf(norm));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
        }
        return new ArrayList<>(out);
    }

    private static List<UserRole> resolveRolesFromReferer(String referer) {
        try {
            URI uri = URI.create(referer.trim());
            String path = uri.getPath();
            if (path == null) return List.of();
            String lower = path.toLowerCase(Locale.ROOT);
            if (lower.endsWith("/dashboards/events.html")) return List.of(UserRole.EVENT_MANAGEMENT);
            if (lower.endsWith("/dashboards/vendors.html") || lower.endsWith("/dashboards/service-vendor.html")) {
                return List.of(UserRole.VENDOR);
            }
            if (lower.endsWith("/dashboards/brands.html")
                    || lower.endsWith("/brand/dashboard")
                    || lower.endsWith("/brand/onboarding")) {
                return List.of(UserRole.BRAND);
            }
            if (lower.endsWith("/dashboards/investor.html")) return List.of(UserRole.INVESTOR);
            if (lower.endsWith("/dashboards/casting.html") || "/dashboard.html".equals(lower)) {
                return List.of(UserRole.CASTING);
            }
            if (lower.endsWith("/dashboards/production-house.html")) {
                return List.of(UserRole.PRODUCTION_HOUSE);
            }
            if (lower.endsWith("/dashboards/admin.html") || lower.endsWith("/admin/dashboard.html")) {
                return List.of(UserRole.ADMIN);
            }
            if (lower.endsWith("/dashboards/users.html")) return List.of(UserRole.USER);
            if (lower.endsWith("/dashboards/actors.html")) return List.of(UserRole.ACTOR);
            if (lower.endsWith("/dashboards/influencer.html")) return List.of(UserRole.INFLUENCER);
            if (lower.endsWith("/dashboards/unified.html")) {
                String refRole = extractQueryParam(uri.getRawQuery(), "role");
                if (refRole != null && !refRole.isBlank()) {
                    List<UserRole> parsed = parsePortalRoleTokens(refRole);
                    if (!parsed.isEmpty()) return parsed;
                }
                return List.of(UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
            }
            return List.of();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private static String extractQueryParam(String query, String key) {
        if (query == null || query.isBlank() || key == null) return null;
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            String k = eq >= 0 ? pair.substring(0, eq) : pair;
            String decodedK = URLDecoder.decode(k, StandardCharsets.UTF_8);
            if (key.equals(decodedK)) {
                String v = eq >= 0 ? pair.substring(eq + 1) : "";
                return URLDecoder.decode(v, StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private UserAccount validateUserStatus(UserAccount user) {
        if (user.isSuspended()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account is currently suspended by Admin.");
        }
        UserRole role = user.getRole();
        boolean skipPendingApproval = role == UserRole.ADMIN
                || role == UserRole.PRODUCTION_HOUSE
                || role == UserRole.ACTOR
                || role == UserRole.INFLUENCER
                || role == UserRole.USER;
        if (!skipPendingApproval && user.getVerificationStatus() == VerificationStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your registration is waiting for Admin approval.");
        }
        if (!skipPendingApproval && user.getVerificationStatus() == VerificationStatus.REJECTED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your registration was rejected by Admin. Please contact support.");
        }
        return user;
    }
}
