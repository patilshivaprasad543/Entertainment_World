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

import java.util.Arrays;

/**
 * Server-side HttpSession authorization helper.
 * Never trusts role or user IDs supplied by browser headers or parameters.
 */
@Service
public class SessionAuthService {

    public static final String SESSION_USER_ID = "EW_USER_ID";
    public static final String SESSION_USER_ROLE = "EW_USER_ROLE";
    public static final String SESSION_ROLE_PREFIX = "EW_USER_ID_";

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
        if (session != null) {
            session.invalidate();
        }
    }

    public java.util.Optional<UserAccount> getCurrentUser(HttpServletRequest request) {
        String portalHint = request != null ? request.getHeader("X-EW-Portal-Role") : null;
        return getCurrentUserForPortal(request, portalHint);
    }

    public java.util.Optional<UserAccount> getCurrentUserForPortal(HttpServletRequest request, String requestedRole) {
        UserRole targetRole = parsePortalRole(requestedRole);
        HttpSession session = request.getSession(false);
        if (targetRole != null) {
            if (session != null) {
                Object roleIdObj = session.getAttribute(SESSION_ROLE_PREFIX + targetRole.name());
                if (roleIdObj instanceof Long roleUserId) {
                    java.util.Optional<UserAccount> hit = userAccountRepository.findById(roleUserId)
                            .filter(u -> !u.isSuspended() && u.getRole() == targetRole);
                    if (hit.isPresent()) return hit;
                }
                if (targetRole == UserRole.ACTOR) {
                    Object infIdObj = session.getAttribute(SESSION_ROLE_PREFIX + UserRole.INFLUENCER.name());
                    if (infIdObj instanceof Long infUserId) {
                        java.util.Optional<UserAccount> infHit = userAccountRepository.findById(infUserId)
                                .filter(u -> !u.isSuspended() && u.getRole() == UserRole.INFLUENCER);
                        if (infHit.isPresent()) return infHit;
                    }
                }
                if (session.getAttribute(SESSION_USER_ID) instanceof Long activeId) {
                    java.util.Optional<UserAccount> active = userAccountRepository.findById(activeId)
                            .filter(u -> !u.isSuspended() && (u.getRole() == targetRole || (targetRole == UserRole.ACTOR && u.getRole() == UserRole.INFLUENCER)));
                    if (active.isPresent()) return active;
                }
            }
            return resolveBearerUser(request)
                    .filter(u -> u.getRole() == targetRole || (targetRole == UserRole.ACTOR && u.getRole() == UserRole.INFLUENCER));
        }

        if (session != null && session.getAttribute(SESSION_USER_ID) != null) {
            Long userId = (Long) session.getAttribute(SESSION_USER_ID);
            return userAccountRepository.findById(userId).filter(u -> !u.isSuspended());
        }
        return resolveBearerUser(request);
    }

    private UserRole parsePortalRole(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return UserRole.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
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
        if (session == null) {
            UserAccount bearerUser = resolveBearerUser(request).orElse(null);
            if (bearerUser != null) {
                if (allowedRoles != null && allowedRoles.length > 0 && Arrays.stream(allowedRoles).noneMatch(r -> r == bearerUser.getRole())) {
                    validateUserStatus(bearerUser);
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied for role: " + bearerUser.getRole().getDisplayName());
                }
                return validateUserStatus(bearerUser);
            }
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in first.");
        }

        Long activeId = (Long) session.getAttribute(SESSION_USER_ID);
        UserAccount activeUser = activeId != null ? userAccountRepository.findById(activeId).orElse(null) : null;

        if (allowedRoles != null && allowedRoles.length > 0) {
            if (activeUser != null && Arrays.stream(allowedRoles).anyMatch(r -> r == activeUser.getRole())) {
                return validateUserStatus(activeUser);
            }
            for (UserRole role : allowedRoles) {
                Object roleIdObj = session.getAttribute(SESSION_ROLE_PREFIX + role.name());
                if (roleIdObj instanceof Long roleUserId) {
                    UserAccount roleUser = userAccountRepository.findById(roleUserId).orElse(null);
                    if (roleUser != null && roleUser.getRole() == role) {
                        return validateUserStatus(roleUser);
                    }
                }
            }
            if (activeUser == null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in first.");
            }
            validateUserStatus(activeUser);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied for role: " + activeUser.getRole().getDisplayName());
        }

        String portalHint = request.getHeader("X-EW-Portal-Role");
        UserRole hintedRole = parsePortalRole(portalHint);
        if (hintedRole != null) {
            UserAccount portalUser = getCurrentUserForPortal(request, hintedRole.name())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in first."));
            return validateUserStatus(portalUser);
        }

        if (activeUser == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, activeId == null ? "Please sign in first." : "Session is no longer valid.");
        }
        return validateUserStatus(activeUser);
    }

    private UserAccount validateUserStatus(UserAccount user) {
        if (user.isSuspended()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account is currently suspended by Admin.");
        }
        UserRole role = user.getRole();
        boolean skipPendingApproval = role == UserRole.ADMIN
                || role == UserRole.ACTOR
                || role == UserRole.INFLUENCER
                || role == UserRole.USER;
        if (!skipPendingApproval && user.getVerificationStatus() == VerificationStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your registration is waiting for Admin approval.");
        }
        if (role != UserRole.ADMIN && user.getVerificationStatus() == VerificationStatus.REJECTED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your registration was rejected by Admin. Please contact support.");
        }
        return user;
    }
}
