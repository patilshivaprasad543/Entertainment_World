package com.example.demo.unit;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.PlatformValidationService;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.service.WorkspaceJwtService;
import in.sp.main.service.PasswordService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CoreServicesAndSecurityUnitTest {

    @Mock private UserAccountRepository userAccountRepository;
    @Mock private HttpServletRequest request;
    @Mock private HttpSession session;

    @InjectMocks
    private SessionAuthService sessionAuthService;

    private final PasswordService passwordService = new PasswordService();
    private final PlatformValidationService validationService = new PlatformValidationService();
    private final WorkspaceJwtService jwtService = new WorkspaceJwtService("UNIT_TEST_HMAC_SECRET_KEY_AT_LEAST_32_CHARS");

    @Test
    void passwordServiceHashesWithUniqueSaltAndVerifiesSafely() {
        String h1 = passwordService.hash("MyStrongPass#2026");
        String h2 = passwordService.hash("MyStrongPass#2026");

        assertNotEquals(h1, h2, "Salted PBKDF2 hashes must differ for identical inputs");
        assertTrue(h1.contains(":"));
        assertTrue(passwordService.matches("MyStrongPass#2026", h1));
        assertFalse(passwordService.matches("WrongPassword", h1));
        assertFalse(passwordService.matches(null, h1));
        assertFalse(passwordService.matches("anything", "not-a-valid-hash"));
    }

    @Test
    void jwtServiceIssuesValidTokenAndRejectsTamperedOrMalformedTokens() {
        String token = jwtService.issueToken(42L, "brand@example.com", 7L, "OWNER");

        assertEquals(Optional.of(42L), jwtService.parseUserId(token));
        assertEquals(Optional.empty(), jwtService.parseUserId(""));
        assertEquals(Optional.empty(), jwtService.parseUserId("invalid.token"));

        String[] parts = token.split("\\.");
        String tamperedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"1\",\"exp\":9999999999}".getBytes(StandardCharsets.UTF_8));
        assertEquals(Optional.empty(), jwtService.parseUserId(parts[0] + "." + tamperedPayload + "." + parts[2]));
    }

    @Test
    void platformValidationEnforcesStateMachinesAndOwnership() {
        assertEquals("ACCEPTED", validationService.validateTransition("QUOTATION", "SENT", "ACCEPTED"));
        assertEquals("PAID", validationService.validateTransition("PAYMENT", "PARTIALLY_PAID", "PAID"));
        assertEquals("CONFIRMED", validationService.validateTransition("BOOKING", "ACCEPTED", "CONFIRMED"));

        ResponseStatusException badTransition = assertThrows(ResponseStatusException.class,
                () -> validationService.validateTransition("QUOTATION", "DRAFT", "ACCEPTED"));
        assertEquals(HttpStatus.CONFLICT, badTransition.getStatusCode());

        UserAccount owner = new UserAccount("Owner", "owner@test.com", "pw", UserRole.USER);
        ReflectionTestUtils.setField(owner, "id", 10L);
        UserAccount stranger = new UserAccount("Stranger", "stranger@test.com", "pw", UserRole.USER);
        ReflectionTestUtils.setField(stranger, "id", 20L);
        UserAccount admin = new UserAccount("Admin", "admin@test.com", "pw", UserRole.ADMIN);
        ReflectionTestUtils.setField(admin, "id", 1L);

        assertDoesNotThrow(() -> validationService.requireOwnershipOrAdmin(owner, 10L, "booking"));
        assertDoesNotThrow(() -> validationService.requireOwnershipOrAdmin(admin, 10L, "booking"));
        ResponseStatusException forbidden = assertThrows(ResponseStatusException.class,
                () -> validationService.requireOwnershipOrAdmin(stranger, 10L, "booking"));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
    }

    @Test
    void sessionAuthServiceEnforcesRoleAndAccountStatus() {
        UserAccount actor = new UserAccount("Actor", "actor@test.com", "pw", UserRole.ACTOR);
        ReflectionTestUtils.setField(actor, "id", 15L);
        actor.setVerificationStatus(VerificationStatus.APPROVED);

        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionAuthService.SESSION_USER_ID)).thenReturn(15L);
        when(userAccountRepository.findById(15L)).thenReturn(Optional.of(actor));

        assertEquals(actor, sessionAuthService.requireUser(request, UserRole.ACTOR));

        ResponseStatusException wrongRole = assertThrows(ResponseStatusException.class,
                () -> sessionAuthService.requireUser(request, UserRole.ADMIN));
        assertEquals(HttpStatus.FORBIDDEN, wrongRole.getStatusCode());

        actor.setSuspended(true);
        ResponseStatusException suspended = assertThrows(ResponseStatusException.class,
                () -> sessionAuthService.requireUser(request, UserRole.ACTOR));
        assertEquals(HttpStatus.FORBIDDEN, suspended.getStatusCode());

        actor.setSuspended(false);
        actor.setVerificationStatus(VerificationStatus.PENDING);
        assertEquals(actor, sessionAuthService.requireUser(request, UserRole.ACTOR));

        UserAccount vendor = new UserAccount("Vendor", "vendor@test.com", "pw", UserRole.VENDOR);
        ReflectionTestUtils.setField(vendor, "id", 16L);
        vendor.setVerificationStatus(VerificationStatus.PENDING);
        when(session.getAttribute(SessionAuthService.SESSION_USER_ID)).thenReturn(16L);
        when(userAccountRepository.findById(16L)).thenReturn(Optional.of(vendor));
        ResponseStatusException pending = assertThrows(ResponseStatusException.class,
                () -> sessionAuthService.requireUser(request, UserRole.VENDOR));
        assertEquals(HttpStatus.FORBIDDEN, pending.getStatusCode());
    }
}
