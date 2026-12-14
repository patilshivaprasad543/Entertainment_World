package com.talentplatform.brand.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorNotification;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.example.demo.service.EmailOtpService;
import com.example.demo.service.PortalBridgeService;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.enums.WorkspaceRole;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.BrandWorkspaceSopRule;
import com.talentplatform.brand.model.Campaign;
import com.talentplatform.brand.model.Notification;
import com.talentplatform.brand.model.TeamMember;
import com.talentplatform.brand.model.WorkspaceAuditLog;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.BrandWorkspaceSopRuleRepository;
import com.talentplatform.brand.repository.NotificationRepository;
import com.talentplatform.brand.repository.TeamMemberRepository;
import com.talentplatform.brand.service.CampaignWorkflowService;
import com.talentplatform.brand.service.SubscriptionGuardService;
import com.talentplatform.brand.service.WorkspaceAccessService;
import com.talentplatform.brand.service.WorkspaceAuditService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/v1/brand")
public class WorkspaceGovernanceController {

    private final WorkspaceAccessService accessService;
    private final WorkspaceAuditService auditService;
    private final CampaignWorkflowService workflowService;
    private final SubscriptionGuardService guard;
    private final TeamMemberRepository members;
    private final BrandProfileRepository brands;
    private final UserAccountRepository userAccounts;
    private final SessionAuthService sessionAuthService;
    private final PortalBridgeService portalBridgeService;
    private final EmailOtpService emailOtpService;

    @Autowired(required = false)
    private BrandWorkspaceSopRuleRepository sopRuleRepo;

    @Autowired(required = false)
    private NotificationRepository brandNotifRepo;

    @Autowired(required = false)
    private VendorNotificationRepository userNotifRepo;

    @Autowired(required = false)
    private in.sp.main.service.PasswordService passwordService;

    private static final java.security.SecureRandom SECURE_RANDOM = new java.security.SecureRandom();

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public WorkspaceGovernanceController(WorkspaceAccessService accessService,
                                       WorkspaceAuditService auditService,
                                       CampaignWorkflowService workflowService,
                                       SubscriptionGuardService guard,
                                       TeamMemberRepository members,
                                       BrandProfileRepository brands,
                                       UserAccountRepository userAccounts,
                                       SessionAuthService sessionAuthService,
                                       PortalBridgeService portalBridgeService,
                                       EmailOtpService emailOtpService) {
        this.accessService = accessService;
        this.auditService = auditService;
        this.workflowService = workflowService;
        this.guard = guard;
        this.members = members;
        this.brands = brands;
        this.userAccounts = userAccounts;
        this.sessionAuthService = sessionAuthService;
        this.portalBridgeService = portalBridgeService;
        this.emailOtpService = emailOtpService;
    }

    @GetMapping("/{brandId}/team-summary")
    public Map<String, Object> teamSummary(@PathVariable("brandId") Long brandId, HttpServletRequest request) {
        var membership = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN);
        BrandProfile brand = membership.brand();
        List<TeamMember> all = members.findByBrandId(brandId);
        long seatsUsed = all.stream()
                .filter(m -> "ACTIVE".equalsIgnoreCase(m.getStatus()) || "PENDING".equalsIgnoreCase(m.getStatus()))
                .count();
        long activeCount = all.stream().filter(m -> "ACTIVE".equalsIgnoreCase(m.getStatus())).count();
        long pendingCount = all.stream().filter(m -> "PENDING".equalsIgnoreCase(m.getStatus())).count();
        Map<String, Object> out = new LinkedHashMap<>();
        long teamsUsed = all.stream()
                .filter(m -> !"REVOKED".equalsIgnoreCase(m.getStatus()) && !"CANCELLED".equalsIgnoreCase(m.getStatus()))
                .filter(m -> brand.getAccountEmail() == null || m.getEmail() == null
                        || !brand.getAccountEmail().trim().equalsIgnoreCase(m.getEmail().trim()))
                .count();
        int maxTeamsLimit = brand.getPlanType() != null ? brand.getPlanType().getMaxTeamsLimit() : 1;
        out.put("members", all.stream().map(m -> toMemberDto(m, brand)).toList());
        out.put("seatsUsed", seatsUsed);
        out.put("activeSeats", activeCount);
        out.put("pendingInvites", pendingCount);
        out.put("seatsLimit", brand.getTeamSeatsLimit());
        out.put("teamsUsed", teamsUsed);
        out.put("maxTeamsLimit", maxTeamsLimit);
        out.put("adminSeatsUsed", accessService.countAdminSeats(brandId));
        out.put("maxAdminSeats", WorkspaceAccessService.MAX_ADMIN_SEATS);
        out.put("sopRules", getOrDefaultSopRuleMap(brandId));
        return out;
    }

    @PostMapping("/{brandId}/team-credentials")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createMemberCredentials(@PathVariable("brandId") Long brandId,
                                                       @RequestBody Map<String, Object> body,
                                                       HttpServletRequest request) {
        var membership = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN);
        guard.requireTeamSeat(brandId);
        enforceTeamCountLimit(membership.brand());

        String email = body == null ? "" : str(body.get("email")).toLowerCase(Locale.ROOT);
        String fullName = body == null ? "" : str(body.get("fullName"));
        String designation = body == null ? "" : str(body.get("designation"));
        String rawRole = body == null || str(body.get("role")).isEmpty() ? "CAMPAIGN_MANAGER" : str(body.get("role"));
        boolean generatePassword = body != null && (Boolean.TRUE.equals(body.get("generatePassword"))
                || "true".equalsIgnoreCase(str(body.get("generatePassword"))));
        String rawPassword = body == null ? "" : (body.get("password") == null ? "" : String.valueOf(body.get("password")));

        if (email.isBlank() || !email.contains("@")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid team member email is required.");
        }
        String generatedPlaintext = null;
        if (generatePassword || rawPassword.isBlank()) {
            if (!generatePassword && rawPassword.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password (min 6 characters) or Generate Password option is required.");
            }
            generatedPlaintext = generateStrongPassword();
            rawPassword = generatedPlaintext;
        }
        if (rawPassword.length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at least 6 characters.");
        }

        WorkspaceRole targetRole;
        try {
            targetRole = WorkspaceRole.fromString(rawRole);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported workspace role: " + rawRole);
        }

        accessService.enforceAdminSeatLimit(brandId, targetRole, null);

        Optional<TeamMember> existingMember = members.findFirstByBrandIdAndEmailIgnoreCase(brandId, email);
        if (existingMember.isPresent()
                && !"REVOKED".equalsIgnoreCase(existingMember.get().getStatus())
                && !"CANCELLED".equalsIgnoreCase(existingMember.get().getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This email is already in your workspace team.");
        }

        String resolvedName = fullName.isBlank() ? email.split("@")[0] : fullName;
        String storedPass = passwordService != null ? passwordService.hash(rawPassword) : rawPassword;

        UserAccount user = userAccounts.findByEmailAndRole(email, UserRole.BRAND)
                .orElseGet(() -> new UserAccount(resolvedName, email, storedPass, UserRole.BRAND));
        user.setFullName(resolvedName);
        user.setPassword(storedPass);
        user.setOrganizationName(membership.brand().getBrandName());
        user.setVerificationStatus(VerificationStatus.APPROVED);
        user.setSuspended(false);
        UserAccount savedUser = userAccounts.save(user);

        TeamMember member = existingMember.orElseGet(TeamMember::new);
        member.setBrandId(brandId);
        member.setUserId(savedUser.getId());
        List<String> selectedRoles = new ArrayList<>();
        Object rawRolesObj = body != null ? body.get("roles") : null;
        if (rawRolesObj instanceof Collection<?> col) {
            for (Object item : col) {
                String s = str(item);
                if (!s.isBlank()) {
                    try {
                        String norm = WorkspaceRole.fromString(s).name();
                        if (!selectedRoles.contains(norm)) selectedRoles.add(norm);
                    } catch (IllegalArgumentException ignored) {}
                }
            }
        }
        if (selectedRoles.isEmpty()) {
            selectedRoles.add(targetRole.name());
        }
        int maxPlanRoles = membership.brand().getPlanType() != null
                ? membership.brand().getPlanType().getTeamSeatsLimit()
                : 1;
        if (selectedRoles.size() > maxPlanRoles) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Your current subscription plan allows selecting up to " + maxPlanRoles + " roles.");
        }
        targetRole = WorkspaceRole.fromString(selectedRoles.get(0));

        member.setEmail(email);
        member.setFullName(resolvedName);
        member.setDesignation(designation.isBlank() ? targetRole.name() : designation);
        member.setRole(targetRole.name());
        member.setAllowedRoles(String.join(",", selectedRoles));
        member.setStatus("ACTIVE");
        member.setInviteToken(null);
        member.setInvitedByUserId(membership.user().getId());
        member.setCreatedAt(LocalDateTime.now());
        member.setAcceptedAt(LocalDateTime.now());
        applyGranularFields(member, body);
        TeamMember savedMember = members.save(member);

        auditService.record(brandId, membership.user(), membership.role(), "TEAMMATE_CREDENTIAL_CREATED", "TEAM_MEMBER", savedMember.getId(),
                "Created login credentials for " + email + " as " + targetRole.name());
        notifyBrandAndOptionalUser(membership.brand(), email, "TEAMMATE_CREDENTIAL_CREATED",
                "Workspace Credentials Created",
                membership.user().getFullName() + " created your Brand Workspace login for " + membership.brand().getBrandName()
                        + " as " + targetRole.name() + ".",
                savedMember.getId());

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("member", toMemberDto(savedMember, membership.brand()));
        resp.put("email", email);
        resp.put("workspaceRole", targetRole.name());
        resp.put("allowedRoles", savedMember.getAllowedRoles());
        resp.put("generatedPassword", generatedPlaintext);
        resp.put("loginUrl", "/brands-login.html");
        return resp;
    }

    private void enforceTeamCountLimit(BrandProfile brand) {
        int maxSeats = brand.getTeamSeatsLimit() > 0
                ? brand.getTeamSeatsLimit()
                : (brand.getPlanType() != null ? brand.getPlanType().getMaxTeamsLimit() : 1);
        long activeSeats = members.findByBrandIdOrderByCreatedAtAscIdAsc(brand.getId()).stream()
                .filter(m -> !"REVOKED".equalsIgnoreCase(m.getStatus()) && !"CANCELLED".equalsIgnoreCase(m.getStatus()))
                .count();
        if (activeSeats >= maxSeats) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Your current plan allows up to " + maxSeats + " team seats. Remove a seat or upgrade your plan.");
        }
    }

    private static String generateStrongPassword() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789@#$!";
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(chars.charAt(SECURE_RANDOM.nextInt(chars.length())));
        }
        return sb.toString();
    }

    @PostMapping("/{brandId}/team-invites")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> inviteMember(@PathVariable("brandId") Long brandId,
                                            @RequestBody Map<String, Object> body,
                                            HttpServletRequest request) {
        var membership = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN);
        guard.requireTeamSeat(brandId);
        enforceTeamCountLimit(membership.brand());

        String email = body == null ? "" : str(body.get("email")).toLowerCase(Locale.ROOT);
        String fullName = body == null ? "" : str(body.get("fullName"));
        String designation = body == null ? "" : str(body.get("designation"));
        String rawRole = body == null || str(body.get("role")).isEmpty() ? "VIEWER" : str(body.get("role"));

        if (email.isBlank() || !email.contains("@")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid team member email is required.");
        }

        WorkspaceRole targetRole;
        try {
            targetRole = WorkspaceRole.fromString(rawRole);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Role must be ADMIN, EDITOR, APPROVER, VIEWER, CAMPAIGN_MANAGER, FINANCE_MANAGER, TALENT_SCOUT, or CONTENT_REVIEWER.");
        }

        accessService.enforceAdminSeatLimit(brandId, targetRole, null);

        Optional<TeamMember> existing = members.findFirstByBrandIdAndEmailIgnoreCase(brandId, email);
        if (existing.isPresent()
                && !"REVOKED".equalsIgnoreCase(existing.get().getStatus())
                && !"CANCELLED".equalsIgnoreCase(existing.get().getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This email is already in your workspace team.");
        }

        TeamMember member = existing.orElseGet(TeamMember::new);
        member.setBrandId(brandId);
        member.setEmail(email);
        member.setFullName(fullName.isBlank() ? email.split("@")[0] : fullName);
        member.setDesignation(designation.isBlank() ? targetRole.name() : designation);
        member.setRole(targetRole.name());
        member.setStatus("PENDING");
        member.setInviteToken(UUID.randomUUID().toString());
        member.setInviteExpiresAt(LocalDateTime.now().plusDays(7));
        member.setInvitedByUserId(membership.user().getId());
        member.setCreatedAt(LocalDateTime.now());
        member.setUserId(null);
        member.setAcceptedAt(null);
        applyGranularFields(member, body);
        TeamMember saved = members.save(member);

        String invitePath = "/brands-login.html?inviteToken=" + saved.getInviteToken();
        try {
            String workspaceName = membership.brand().getBrandName() != null ? membership.brand().getBrandName() : "Brand Workspace";
            emailOtpService.sendPlainEmail(
                    email,
                    "You're invited to " + workspaceName + " on Entertainment World",
                    "Hello " + saved.getFullName() + ",\n\n"
                            + membership.user().getFullName() + " has invited you to join " + workspaceName
                            + " with the role: " + targetRole.name() + ".\n\n"
                            + "Accept your invite and set your password here:\n"
                            + "http://localhost:8008" + invitePath + "\n\n"
                            + "This invite expires in 7 days."
            );
        } catch (Exception ignored) {
            // Invite link is also returned in the API response for Admin UI copy/sharing
        }

        auditService.record(brandId, membership.user(), membership.role(), "TEAMMATE_INVITED", "TEAM_MEMBER", saved.getId(),
                "Invited " + email + " as " + targetRole.name() + " (scope: " + saved.getCampaignScope() + ")");
        notifyBrandAndOptionalUser(membership.brand(), email, "TEAMMATE_INVITED",
                "Teammate Invited",
                membership.user().getFullName() + " invited " + email + " as " + targetRole.name() + ".",
                saved.getId());
        if ("ASSIGNED".equalsIgnoreCase(saved.getCampaignScope()) && saved.getAssignedCampaignIds() != null && !saved.getAssignedCampaignIds().isBlank()) {
            notifyBrandAndOptionalUser(membership.brand(), email, "CAMPAIGN_ASSIGNED",
                    "Assigned to Brand Campaigns",
                    "You were assigned to campaign ID(s): " + saved.getAssignedCampaignIds() + " in " + membership.brand().getBrandName() + ".",
                    saved.getId());
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("member", toMemberDto(saved, membership.brand()));
        resp.put("inviteUrl", invitePath);
        resp.put("adminSeatsUsed", accessService.countAdminSeats(brandId));
        resp.put("maxAdminSeats", WorkspaceAccessService.MAX_ADMIN_SEATS);
        return resp;
    }

    @PostMapping("/{brandId}/team-invites/{memberId}/resend")
    public Map<String, Object> resendInvite(@PathVariable("brandId") Long brandId,
                                            @PathVariable("memberId") Long memberId,
                                            HttpServletRequest request) {
        var membership = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN);
        TeamMember target = members.findById(memberId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team invite not found."));
        if (!brandId.equals(target.getBrandId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Team member does not belong to this workspace.");
        }
        if (!"PENDING".equalsIgnoreCase(target.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending invites can be resent.");
        }
        target.setInviteToken(UUID.randomUUID().toString());
        target.setInviteExpiresAt(LocalDateTime.now().plusDays(7));
        TeamMember saved = members.save(target);
        String invitePath = "/brands-login.html?inviteToken=" + saved.getInviteToken();
        try {
            emailOtpService.sendPlainEmail(saved.getEmail(),
                    "Reminder: Workspace Invite to " + membership.brand().getBrandName(),
                    "Accept your invite here: http://localhost:8008" + invitePath);
        } catch (Exception ignored) {}
        auditService.record(brandId, membership.user(), membership.role(), "TEAMMATE_INVITE_RESENT", "TEAM_MEMBER", saved.getId(),
                "Resent invite to " + saved.getEmail());
        return Map.of("member", toMemberDto(saved, membership.brand()), "inviteUrl", invitePath);
    }

    @DeleteMapping("/{brandId}/team-invites/{memberId}/cancel")
    public Map<String, Object> cancelInvite(@PathVariable("brandId") Long brandId,
                                            @PathVariable("memberId") Long memberId,
                                            HttpServletRequest request) {
        var membership = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN);
        TeamMember target = members.findById(memberId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team invite not found."));
        if (!brandId.equals(target.getBrandId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Team member does not belong to this workspace.");
        }
        if (!"PENDING".equalsIgnoreCase(target.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending invites can be cancelled.");
        }
        target.setStatus("CANCELLED");
        target.setInviteToken(null);
        members.save(target);
        auditService.record(brandId, membership.user(), membership.role(), "INVITE_CANCELLED", "TEAM_MEMBER", target.getId(),
                "Cancelled pending invite for " + target.getEmail());
        return Map.of("cancelled", true, "memberId", memberId);
    }

    @PutMapping("/{brandId}/team-members/{memberId}/permissions")
    public Map<String, Object> updateMemberPermissions(@PathVariable("brandId") Long brandId,
                                                       @PathVariable("memberId") Long memberId,
                                                       @RequestBody Map<String, Object> body,
                                                       HttpServletRequest request) {
        var membership = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN);
        TeamMember target = members.findById(memberId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team member not found."));
        if (!brandId.equals(target.getBrandId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Team member does not belong to this workspace.");
        }
        if ("REVOKED".equalsIgnoreCase(target.getStatus()) || "CANCELLED".equalsIgnoreCase(target.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot update permissions of an inactive member.");
        }

        WorkspaceRole oldRole = WorkspaceRole.fromString(target.getRole());
        boolean isOwnerSeat = membership.brand().getAccountEmail() != null
                && target.getEmail() != null
                && membership.brand().getAccountEmail().trim().equalsIgnoreCase(target.getEmail().trim());
        if (body != null && body.get("role") != null && !str(body.get("role")).isEmpty()) {
            WorkspaceRole newRole = WorkspaceRole.fromString(str(body.get("role")));
            if (isOwnerSeat && newRole != WorkspaceRole.ADMIN) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "The workspace Owner / Admin cannot be downgraded.");
            }
            if (oldRole == WorkspaceRole.ADMIN && newRole != WorkspaceRole.ADMIN && accessService.countAdminSeats(brandId) <= 1) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Workspace must retain at least 1 Owner / Admin seat.");
            }
            accessService.enforceAdminSeatLimit(brandId, newRole, target.getId());
            target.setRole(newRole.name());
        }

        String prevAssigned = target.getAssignedCampaignIds() == null ? "" : target.getAssignedCampaignIds();
        applyGranularFields(target, body);
        TeamMember saved = members.save(target);

        auditService.record(brandId, membership.user(), membership.role(), "PERMISSIONS_UPDATED", "TEAM_MEMBER", saved.getId(),
                "Updated permissions/scope for " + saved.getEmail() + " (role: " + saved.getRole() + ", scope: " + saved.getCampaignScope() + ")");

        String newAssigned = saved.getAssignedCampaignIds() == null ? "" : saved.getAssignedCampaignIds();
        if ("ASSIGNED".equalsIgnoreCase(saved.getCampaignScope()) && !newAssigned.isBlank() && !newAssigned.equals(prevAssigned)) {
            notifyBrandAndOptionalUser(membership.brand(), saved.getEmail(), "CAMPAIGN_ASSIGNED",
                    "Campaign Assignment Updated",
                    "You were assigned to campaign ID(s): " + newAssigned + " in " + membership.brand().getBrandName() + ".",
                    saved.getId());
        }
        return toMemberDto(saved, membership.brand());
    }

    @PatchMapping("/{brandId}/team-members/{memberId}/role")
    public TeamMember updateMemberRole(@PathVariable("brandId") Long brandId,
                                       @PathVariable("memberId") Long memberId,
                                       @RequestBody Map<String, String> body,
                                       HttpServletRequest request) {
        var membership = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN);
        TeamMember target = members.findById(memberId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team member not found."));
        if (!brandId.equals(target.getBrandId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Team member does not belong to this workspace.");
        }

        WorkspaceRole newRole;
        try {
            newRole = WorkspaceRole.fromString(body == null ? "" : body.get("role"));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Role must be ADMIN, EDITOR, APPROVER, VIEWER, CAMPAIGN_MANAGER, FINANCE_MANAGER, TALENT_SCOUT, or CONTENT_REVIEWER.");
        }

        WorkspaceRole oldRole = WorkspaceRole.fromString(target.getRole());
        boolean isOwnerSeat = membership.brand().getAccountEmail() != null
                && target.getEmail() != null
                && membership.brand().getAccountEmail().trim().equalsIgnoreCase(target.getEmail().trim());
        if (isOwnerSeat && newRole != WorkspaceRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The workspace Owner / Admin cannot be downgraded.");
        }
        if (oldRole == WorkspaceRole.ADMIN && newRole != WorkspaceRole.ADMIN && accessService.countAdminSeats(brandId) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Workspace must retain at least 1 Admin seat.");
        }
        accessService.enforceAdminSeatLimit(brandId, newRole, target.getId());

        target.setRole(newRole.name());
        TeamMember saved = members.save(target);
        auditService.record(brandId, membership.user(), membership.role(), "ROLE_UPDATED", "TEAM_MEMBER", saved.getId(),
                "Updated " + saved.getEmail() + " role from " + oldRole.name() + " to " + newRole.name());
        return saved;
    }

    @DeleteMapping("/{brandId}/team-members/{memberId}")
    public Map<String, Object> revokeMember(@PathVariable("brandId") Long brandId,
                                            @PathVariable("memberId") Long memberId,
                                            HttpServletRequest request) {
        var membership = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN);
        TeamMember target = members.findById(memberId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team member not found."));
        if (!brandId.equals(target.getBrandId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Team member does not belong to this workspace.");
        }
        if (Objects.equals(target.getUserId(), membership.user().getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot revoke your own active Admin seat.");
        }
        boolean isOwnerSeat = membership.brand().getAccountEmail() != null
                && target.getEmail() != null
                && membership.brand().getAccountEmail().trim().equalsIgnoreCase(target.getEmail().trim());
        if (isOwnerSeat) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot revoke the workspace Owner / Admin.");
        }
        if (WorkspaceRole.fromString(target.getRole()) == WorkspaceRole.ADMIN && accessService.countAdminSeats(brandId) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Workspace must retain at least 1 Admin seat.");
        }

        target.setStatus("REVOKED");
        target.setInviteToken(null);
        members.save(target);
        auditService.record(brandId, membership.user(), membership.role(), "ACCESS_REVOKED", "TEAM_MEMBER", target.getId(),
                "Revoked workspace access for " + target.getEmail());
        return Map.of("revoked", true, "memberId", memberId);
    }

    @GetMapping("/invites/{token}")
    public Map<String, Object> inspectInvite(@PathVariable("token") String token) {
        TeamMember invite = members.findByInviteToken(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invite link is invalid or already used."));
        if (!"PENDING".equalsIgnoreCase(invite.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This invite is no longer pending.");
        }
        if (invite.getInviteExpiresAt() != null && invite.getInviteExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.GONE, "This invite link has expired.");
        }
        BrandProfile brand = brands.findById(invite.getBrandId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Workspace not found."));
        return Map.of(
                "brandId", brand.getId(),
                "brandName", brand.getBrandName() != null ? brand.getBrandName() : "Brand Workspace",
                "email", invite.getEmail(),
                "fullName", invite.getFullName() != null ? invite.getFullName() : "",
                "role", WorkspaceRole.fromString(invite.getRole()).name()
        );
    }

    @PostMapping("/invites/{token}/accept")
    public Map<String, Object> acceptInvite(@PathVariable("token") String token,
                                            @RequestBody Map<String, String> body,
                                            HttpServletRequest httpRequest) {
        TeamMember invite = members.findByInviteToken(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invite link is invalid or already used."));
        if (!"PENDING".equalsIgnoreCase(invite.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This invite has already been accepted or revoked.");
        }
        if (invite.getInviteExpiresAt() != null && invite.getInviteExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.GONE, "This invite link has expired.");
        }

        String password = body == null ? "" : body.getOrDefault("password", "").trim();
        String fullName = body == null ? "" : body.getOrDefault("fullName", "").trim();
        if (password.length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at least 6 characters.");
        }

        String email = invite.getEmail().trim().toLowerCase(Locale.ROOT);
        String resolvedName = !fullName.isBlank() ? fullName : (invite.getFullName() != null ? invite.getFullName() : email.split("@")[0]);
        UserAccount user = userAccounts.findByEmailAndRole(email, UserRole.BRAND)
                .orElseGet(() -> new UserAccount(resolvedName, email, password, UserRole.BRAND));
        user.setFullName(resolvedName);
        user.setPassword(password);
        user.setVerificationStatus(VerificationStatus.APPROVED);
        user.setSuspended(false);
        UserAccount savedUser = userAccounts.save(user);

        invite.setUserId(savedUser.getId());
        invite.setFullName(savedUser.getFullName());
        invite.setStatus("ACTIVE");
        invite.setInviteToken(null);
        invite.setAcceptedAt(LocalDateTime.now());
        members.save(invite);

        sessionAuthService.establishSession(httpRequest, savedUser);

        WorkspaceRole assignedRole = WorkspaceRole.fromString(invite.getRole());
        auditService.record(invite.getBrandId(), savedUser, assignedRole, "MEMBER_JOINED", "TEAM_MEMBER", invite.getId(),
                savedUser.getEmail() + " accepted workspace invite as " + assignedRole.name());

        return Map.of(
                "brandId", invite.getBrandId(),
                "workspaceRole", assignedRole.name(),
                "email", savedUser.getEmail(),
                "fullName", savedUser.getFullName()
        );
    }

    @PostMapping("/{brandId}/campaigns/{campaignId}/submit-review")
    public Campaign submitForReview(@PathVariable("brandId") Long brandId,
                                    @PathVariable("campaignId") Long campaignId,
                                    HttpServletRequest request) {
        var membership = accessService.requireAccess(request, brandId, WorkspaceRole.EDITOR, WorkspaceRole.ADMIN);
        return workflowService.submitForReview(brandId, campaignId, membership.user(), membership.role());
    }

    @PostMapping("/{brandId}/campaigns/{campaignId}/request-changes")
    public Campaign requestChanges(@PathVariable("brandId") Long brandId,
                                   @PathVariable("campaignId") Long campaignId,
                                   @RequestBody(required = false) Map<String, String> body,
                                   HttpServletRequest request) {
        var membership = accessService.requireAccess(request, brandId, WorkspaceRole.APPROVER, WorkspaceRole.ADMIN);
        String notes = body == null ? null : body.get("notes");
        return workflowService.requestChanges(brandId, campaignId, notes, membership.user(), membership.role());
    }

    @PostMapping("/{brandId}/campaigns/{campaignId}/approve")
    public Campaign approveCampaign(@PathVariable("brandId") Long brandId,
                                    @PathVariable("campaignId") Long campaignId,
                                    @RequestBody(required = false) Map<String, String> body,
                                    HttpServletRequest request) {
        var membership = accessService.requireAccess(request, brandId, WorkspaceRole.APPROVER, WorkspaceRole.ADMIN);
        String notes = body == null ? null : body.get("notes");
        return workflowService.approve(brandId, campaignId, notes, membership.user(), membership.role());
    }

    @PostMapping("/{brandId}/campaigns/{campaignId}/publish")
    public Campaign publishCampaign(@PathVariable("brandId") Long brandId,
                                    @PathVariable("campaignId") Long campaignId,
                                    HttpServletRequest request) {
        var membership = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN);
        guard.requireCampaignSlot(brandId);
        return workflowService.publishLive(brandId, campaignId, membership.user(), membership.role());
    }

    @GetMapping("/{brandId}/sop-rules")
    public Map<String, Object> getSopRules(@PathVariable("brandId") Long brandId, HttpServletRequest request) {
        accessService.requireAccess(request, brandId);
        return getOrDefaultSopRuleMap(brandId);
    }

    @PutMapping("/{brandId}/sop-rules")
    public Map<String, Object> updateSopRules(@PathVariable("brandId") Long brandId,
                                              @RequestBody Map<String, Object> body,
                                              HttpServletRequest request) {
        var membership = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN);
        if (sopRuleRepo == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "SOP Rules repository unavailable.");
        }
        BrandWorkspaceSopRule rule = sopRuleRepo.findByBrandId(brandId).orElseGet(() -> {
            BrandWorkspaceSopRule r = new BrandWorkspaceSopRule();
            r.setBrandId(brandId);
            return r;
        });
        if (body != null) {
            if (body.containsKey("requireFinancialApproval")) {
                rule.setRequireFinancialApproval(Boolean.TRUE.equals(body.get("requireFinancialApproval"))
                        || "true".equalsIgnoreCase(str(body.get("requireFinancialApproval"))));
            }
            if (body.containsKey("financialApprovalThresholdInr")) {
                String rawAmt = str(body.get("financialApprovalThresholdInr"));
                if (!rawAmt.isEmpty()) {
                    try { rule.setFinancialApprovalThresholdInr(new BigDecimal(rawAmt)); } catch (Exception ignored) {}
                }
            }
            if (body.containsKey("requireTwoStepContentSignOff")) {
                rule.setRequireTwoStepContentSignOff(Boolean.TRUE.equals(body.get("requireTwoStepContentSignOff"))
                        || "true".equalsIgnoreCase(str(body.get("requireTwoStepContentSignOff"))));
            }
            if (body.containsKey("pinnedSopChecklist")) {
                rule.setPinnedSopChecklist(str(body.get("pinnedSopChecklist")));
            }
        }
        rule.setUpdatedByEmail(membership.user().getEmail());
        rule.setUpdatedAt(LocalDateTime.now());
        BrandWorkspaceSopRule saved = sopRuleRepo.save(rule);

        String summary = "Financial threshold: "
                + (saved.isRequireFinancialApproval() ? "₹" + saved.getFinancialApprovalThresholdInr() : "OFF")
                + " | 2-step content sign-off: " + (saved.isRequireTwoStepContentSignOff() ? "ON" : "OFF");
        auditService.record(brandId, membership.user(), membership.role(), "SOP_RULE_CHANGED", "SOP_RULE", saved.getId(), summary);
        notifyBrandAndOptionalUser(membership.brand(), null, "SOP_RULE_CHANGED",
                "Workspace SOP Rules Updated",
                membership.user().getFullName() + " updated SOP rules (" + summary + ").",
                saved.getId());
        return toSopRuleMap(saved);
    }

    @PostMapping("/{brandId}/campaigns/{campaignId}/release-payout")
    public Campaign releasePayout(@PathVariable("brandId") Long brandId,
                                  @PathVariable("campaignId") Long campaignId,
                                  HttpServletRequest request) {
        var membership = accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN, WorkspaceRole.FINANCE_MANAGER);
        Campaign saved = workflowService.markCompletedPaid(brandId, campaignId, membership.user(), membership.role());
        auditService.record(brandId, membership.user(), membership.role(), "PAYOUT_RELEASED", "CAMPAIGN", saved.getId(),
                "Released payout for campaign '" + saved.getTitle() + "'.");
        return saved;
    }

    @GetMapping("/{brandId}/audit-logs")
    public List<WorkspaceAuditLog> auditLogs(
            @PathVariable("brandId") Long brandId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String actor,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN, WorkspaceRole.APPROVER, WorkspaceRole.FINANCE_MANAGER);
        LocalDate fromDate = parseDate(from);
        LocalDate toDate = parseDate(to);
        if (str(q).isEmpty() && str(action).isEmpty() && str(actor).isEmpty() && fromDate == null && toDate == null) {
            return auditService.recentForBrand(brandId);
        }
        return auditService.searchForBrand(brandId, q, action, actor, fromDate, toDate);
    }

    @GetMapping("/{brandId}/audit-logs/export")
    public ResponseEntity<byte[]> exportAuditLogsCsv(
            @PathVariable("brandId") Long brandId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String actor,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN, WorkspaceRole.APPROVER, WorkspaceRole.FINANCE_MANAGER);
        List<WorkspaceAuditLog> logs = auditService.searchForBrand(brandId, q, action, actor, parseDate(from), parseDate(to));
        byte[] csv = auditService.toCsv(logs).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"workspace-audit-log-" + brandId + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    private void applyGranularFields(TeamMember member, Map<String, Object> body) {
        if (body == null) return;
        if (body.containsKey("permissions")) {
            Object perms = body.get("permissions");
            if (perms instanceof String s) {
                member.setPermissionsJson(s);
            } else if (perms != null) {
                try { member.setPermissionsJson(MAPPER.writeValueAsString(perms)); } catch (Exception ignored) {}
            }
        }
        if (body.containsKey("campaignScope")) {
            String scope = str(body.get("campaignScope")).toUpperCase(Locale.ROOT);
            member.setCampaignScope("ASSIGNED".equals(scope) ? "ASSIGNED" : "ALL");
        } else if (member.getCampaignScope() == null || member.getCampaignScope().isBlank()) {
            member.setCampaignScope("ALL");
        }
        if (body.containsKey("assignedCampaignIds")) {
            Object rawIds = body.get("assignedCampaignIds");
            if (rawIds instanceof Collection<?> col) {
                member.setAssignedCampaignIds(col.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(",")));
            } else {
                member.setAssignedCampaignIds(str(rawIds));
            }
        }
        if (body.containsKey("accessExpiresAt")) {
            String rawExp = str(body.get("accessExpiresAt"));
            if (rawExp.isEmpty()) {
                member.setAccessExpiresAt(null);
            } else {
                try {
                    member.setAccessExpiresAt(rawExp.length() == 10
                            ? LocalDate.parse(rawExp).atTime(23, 59, 59)
                            : LocalDateTime.parse(rawExp));
                } catch (Exception ignored) {}
            }
        }
    }

    private Map<String, Object> toMemberDto(TeamMember m, BrandProfile brand) {
        WorkspaceRole r = WorkspaceRole.fromString(m.getRole());
        boolean isOwner = brand != null && brand.getAccountEmail() != null && m.getEmail() != null
                && brand.getAccountEmail().trim().equalsIgnoreCase(m.getEmail().trim());
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("allowedRoles", m.getAllowedRoles() != null && !m.getAllowedRoles().isBlank() ? m.getAllowedRoles() : m.getRole());
        dto.put("id", m.getId());
        dto.put("brandId", m.getBrandId());
        dto.put("userId", m.getUserId());
        dto.put("fullName", m.getFullName());
        dto.put("email", m.getEmail());
        dto.put("designation", m.getDesignation());
        dto.put("role", r.name());
        dto.put("status", m.getStatus());
        dto.put("isOwner", isOwner);
        dto.put("campaignScope", m.getCampaignScope() != null ? m.getCampaignScope() : "ALL");
        dto.put("assignedCampaignIds", m.getAssignedCampaignIds() != null ? m.getAssignedCampaignIds() : "");
        dto.put("accessExpiresAt", m.getAccessExpiresAt());
        dto.put("permissions", WorkspaceAccessService.resolveEffectivePermissions(m, r));
        dto.put("createdAt", m.getCreatedAt());
        dto.put("acceptedAt", m.getAcceptedAt());
        if ("PENDING".equalsIgnoreCase(m.getStatus()) && m.getInviteToken() != null) {
            dto.put("inviteToken", m.getInviteToken());
            dto.put("inviteUrl", "/brands-login.html?inviteToken=" + m.getInviteToken());
        }
        return dto;
    }

    private Map<String, Object> getOrDefaultSopRuleMap(Long brandId) {
        if (sopRuleRepo != null) {
            Optional<BrandWorkspaceSopRule> found = sopRuleRepo.findByBrandId(brandId);
            if (found.isPresent()) return toSopRuleMap(found.get());
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("brandId", brandId);
        m.put("requireFinancialApproval", false);
        m.put("financialApprovalThresholdInr", new BigDecimal("50000"));
        m.put("requireTwoStepContentSignOff", false);
        m.put("pinnedSopChecklist", "");
        return m;
    }

    private Map<String, Object> toSopRuleMap(BrandWorkspaceSopRule r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("brandId", r.getBrandId());
        m.put("requireFinancialApproval", r.isRequireFinancialApproval());
        m.put("financialApprovalThresholdInr", r.getFinancialApprovalThresholdInr());
        m.put("requireTwoStepContentSignOff", r.isRequireTwoStepContentSignOff());
        m.put("pinnedSopChecklist", r.getPinnedSopChecklist() != null ? r.getPinnedSopChecklist() : "");
        m.put("updatedByEmail", r.getUpdatedByEmail());
        m.put("updatedAt", r.getUpdatedAt());
        return m;
    }

    private void notifyBrandAndOptionalUser(BrandProfile brand, String targetEmail, String type, String title, String msg, Long refId) {
        if (brandNotifRepo != null && brand != null) {
            Notification n = new Notification();
            n.setBrandId(brand.getId());
            n.setType(type);
            n.setMessage(msg);
            n.setRead(false);
            brandNotifRepo.save(n);
        }
        if (userNotifRepo != null && targetEmail != null && !targetEmail.isBlank()) {
            userAccounts.findByEmailAndRole(targetEmail.trim().toLowerCase(Locale.ROOT), UserRole.BRAND)
                    .ifPresent(u -> userNotifRepo.save(new VendorNotification(u, title, msg, type, refId)));
        }
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        try { return LocalDate.parse(s.trim()); } catch (Exception e) { return null; }
    }
}
