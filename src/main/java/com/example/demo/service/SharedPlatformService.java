package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.entity.ProjectApplication;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.repository.ProjectApplicationRepository;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class SharedPlatformService {

    private static final String MODULE = "SHARED_PLATFORM";
    private static final Path CHAT_UPLOAD_DIR = Paths.get("uploads", "platform-chat").toAbsolutePath().normalize();
    private static final long MAX_CHAT_FILE_BYTES = 10L * 1024L * 1024L;
    private static final Set<String> ALLOWED_IMAGE_EXT = Set.of(".jpg", ".jpeg", ".png", ".webp", ".gif");
    private static final Set<String> TICKET_STATUSES = Set.of("OPEN", "IN_PROGRESS", "WAITING_FOR_USER", "RESOLVED", "CLOSED");

    private final VendorNotificationRepository notificationRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final BookingReviewRepository reviewRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final SupportTicketReplyRepository supportTicketReplyRepository;
    private final UserAccountRepository userAccountRepository;
    private final VenueEnquiryRepository venueEnquiryRepository;
    private final VenueQuotationRepository venueQuotationRepository;
    private final VenueBookingRepository venueBookingRepository;
    private final CategoryVendorBookingRepository categoryVendorBookingRepository;
    private final CategoryVendorQuotationRepository categoryVendorQuotationRepository;
    private final VendorBookingRepository vendorBookingRepository;
    private final EventProfessionalBookingRepository profBookingRepository;
    private final EventOpportunityApplicationRepository eventOppAppRepository;
    private final CampaignApplicationRepository campaignAppRepository;
    private final CampaignInvitationRepository campaignInvRepository;
    private final CampaignParticipantRepository campaignPartRepository;
    private final ProductionCoordinationRequestRepository productionCoordinationRequestRepository;
    private final UserAudienceBookingRepository userAudienceBookingRepository;
    private final EventRepository eventRepository;
    private final InvestmentRequestRepository investmentRequestRepository;
    private final InvestmentDealRepository investmentDealRepository;
    private final CastingCompanyRepository castingCompanyRepository;
    private final CastingProjectRepository castingProjectRepository;
    private final ProjectApplicationRepository projectApplicationRepository;
    private final ArtistProfileRepository artistProfileRepository;
    private final AuditLogService auditLogService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProductionHouseRepository productionHouseRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UserDashboardFlowService userDashboardFlowService;

    public SharedPlatformService(
            VendorNotificationRepository notificationRepository,
            ChatMessageRepository chatMessageRepository,
            BookingReviewRepository reviewRepository,
            SupportTicketRepository supportTicketRepository,
            SupportTicketReplyRepository supportTicketReplyRepository,
            UserAccountRepository userAccountRepository,
            VenueEnquiryRepository venueEnquiryRepository,
            VenueQuotationRepository venueQuotationRepository,
            VenueBookingRepository venueBookingRepository,
            CategoryVendorBookingRepository categoryVendorBookingRepository,
            CategoryVendorQuotationRepository categoryVendorQuotationRepository,
            VendorBookingRepository vendorBookingRepository,
            EventProfessionalBookingRepository profBookingRepository,
            EventOpportunityApplicationRepository eventOppAppRepository,
            CampaignApplicationRepository campaignAppRepository,
            CampaignInvitationRepository campaignInvRepository,
            CampaignParticipantRepository campaignPartRepository,
            ProductionCoordinationRequestRepository productionCoordinationRequestRepository,
            UserAudienceBookingRepository userAudienceBookingRepository,
            EventRepository eventRepository,
            InvestmentRequestRepository investmentRequestRepository,
            InvestmentDealRepository investmentDealRepository,
            CastingCompanyRepository castingCompanyRepository,
            CastingProjectRepository castingProjectRepository,
            ProjectApplicationRepository projectApplicationRepository,
            ArtistProfileRepository artistProfileRepository,
            AuditLogService auditLogService) {
        this.notificationRepository = notificationRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.reviewRepository = reviewRepository;
        this.supportTicketRepository = supportTicketRepository;
        this.supportTicketReplyRepository = supportTicketReplyRepository;
        this.userAccountRepository = userAccountRepository;
        this.venueEnquiryRepository = venueEnquiryRepository;
        this.venueQuotationRepository = venueQuotationRepository;
        this.venueBookingRepository = venueBookingRepository;
        this.categoryVendorBookingRepository = categoryVendorBookingRepository;
        this.categoryVendorQuotationRepository = categoryVendorQuotationRepository;
        this.vendorBookingRepository = vendorBookingRepository;
        this.profBookingRepository = profBookingRepository;
        this.eventOppAppRepository = eventOppAppRepository;
        this.campaignAppRepository = campaignAppRepository;
        this.campaignInvRepository = campaignInvRepository;
        this.campaignPartRepository = campaignPartRepository;
        this.productionCoordinationRequestRepository = productionCoordinationRequestRepository;
        this.userAudienceBookingRepository = userAudienceBookingRepository;
        this.eventRepository = eventRepository;
        this.investmentRequestRepository = investmentRequestRepository;
        this.investmentDealRepository = investmentDealRepository;
        this.castingCompanyRepository = castingCompanyRepository;
        this.castingProjectRepository = castingProjectRepository;
        this.projectApplicationRepository = projectApplicationRepository;
        this.artistProfileRepository = artistProfileRepository;
        this.auditLogService = auditLogService;
    }

    // ==================== 1. SHARED NOTIFICATIONS ====================

    public Map<String, Object> listNotifications(
            UserAccount user, String category, Boolean unreadOnly, LocalDate fromDate, LocalDate toDate, int page, int size) {
        String catNorm = norm(category);
        List<VendorNotification> all = notificationRepository.findByRecipientOrderByCreatedAtDesc(user);
        long unreadCount = all.stream().filter(n -> !n.isReadFlag()).count();

        List<VendorNotification> filtered = all.stream()
                .filter(n -> catNorm.isEmpty() || (n.getType() != null && n.getType().toLowerCase().contains(catNorm)))
                .filter(n -> unreadOnly == null || !unreadOnly || !n.isReadFlag())
                .filter(n -> fromDate == null || (n.getCreatedAt() != null && !n.getCreatedAt().toLocalDate().isBefore(fromDate)))
                .filter(n -> toDate == null || (n.getCreatedAt() != null && !n.getCreatedAt().toLocalDate().isAfter(toDate)))
                .toList();

        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        int fromIdx = Math.min(safePage * safeSize, filtered.size());
        int toIdx = Math.min(fromIdx + safeSize, filtered.size());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("unreadCount", unreadCount);
        res.put("totalCount", filtered.size());
        res.put("page", safePage);
        res.put("size", safeSize);
        res.put("items", filtered.subList(fromIdx, toIdx).stream().map(this::toNotificationMap).toList());
        return res;
    }

    public Map<String, Object> getUnreadNotificationCount(UserAccount user) {
        long count = notificationRepository.findByRecipientOrderByCreatedAtDesc(user).stream()
                .filter(n -> !n.isReadFlag()).count();
        return Map.of("unreadCount", count);
    }

    @Transactional
    public Map<String, Object> markNotificationRead(UserAccount user, Long id) {
        VendorNotification n = notificationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found."));
        if (!n.getRecipient().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot modify another user's notification.");
        }
        n.setReadFlag(true);
        return toNotificationMap(notificationRepository.save(n));
    }

    @Transactional
    public Map<String, Object> markAllNotificationsRead(UserAccount user) {
        List<VendorNotification> unread = notificationRepository.findByRecipientOrderByCreatedAtDesc(user).stream()
                .filter(n -> !n.isReadFlag()).toList();
        for (VendorNotification n : unread) {
            n.setReadFlag(true);
        }
        notificationRepository.saveAll(unread);
        return Map.of("markedRead", unread.size(), "unreadCount", 0);
    }

    // ==================== 2. SHARED MESSAGING (WORKFLOW-SCOPED) ====================

    private void addPartnerId(Set<Long> ids, UserAccount me, UserAccount candidate) {
        if (candidate != null && candidate.getId() != null && !candidate.getId().equals(me.getId())) {
            ids.add(candidate.getId());
        }
    }

    private void addPartnerId(Set<Long> ids, UserAccount me, Long candidateId) {
        if (candidateId != null && !candidateId.equals(me.getId())) {
            ids.add(candidateId);
        }
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.NetworkConnectionRepository networkConnectionRepository;

    @Transactional(readOnly = true)
    public Set<Long> resolveWorkflowConnectedPartnerIds(UserAccount me) {
        Set<Long> ids = new LinkedHashSet<>();
        if (me == null || me.getId() == null) {
            return ids;
        }
        // Mutual Connections accepted by both sides across all portals
        if (networkConnectionRepository != null) {
            networkConnectionRepository.findAcceptedForUser(me).forEach(nc -> {
                UserAccount other = nc.getRequester() != null && nc.getRequester().getId().equals(me.getId())
                        ? nc.getRecipient()
                        : nc.getRequester();
                if (isWorkflowRolePairAllowed(me, other)) {
                    addPartnerId(ids, me, other);
                }
            });
        }
        // Venue Enquiries, Quotations, and Bookings (Organizer <-> Venue Vendor)
        venueEnquiryRepository.findByVendorOrderByIdDesc(me).forEach(e -> addPartnerId(ids, me, e.getRequester()));
        venueEnquiryRepository.findByRequesterOrderByIdDesc(me).forEach(e -> addPartnerId(ids, me, e.getVendor()));
        venueQuotationRepository.findByVendorOrderByIdDesc(me).forEach(q -> {
            if (q.getEnquiry() != null) addPartnerId(ids, me, q.getEnquiry().getRequester());
        });
        venueQuotationRepository.findByEnquiryRequesterOrderByIdDesc(me).forEach(q -> addPartnerId(ids, me, q.getVendor()));
        venueBookingRepository.findByVendorOrderByIdDesc(me).forEach(b -> addPartnerId(ids, me, b.getRequester()));
        venueBookingRepository.findByRequesterOrderByIdDesc(me).forEach(b -> addPartnerId(ids, me, b.getVendor()));

        // Service / Category Vendor Bookings & Quotations (Organizer <-> Service Vendor)
        categoryVendorBookingRepository.findByVendorOrderByIdDesc(me).forEach(b -> addPartnerId(ids, me, b.getOrganizer()));
        categoryVendorBookingRepository.findByOrganizerOrderByIdDesc(me).forEach(b -> addPartnerId(ids, me, b.getVendor()));
        categoryVendorQuotationRepository.findByVendorOrderByIdDesc(me).forEach(q -> addPartnerId(ids, me, q.getOrganizerId()));
        categoryVendorQuotationRepository.findByOrganizerIdOrderByIdDesc(me.getId()).forEach(q -> addPartnerId(ids, me, q.getVendor()));
        vendorBookingRepository.findByVendorOrderByIdDesc(me).forEach(b -> addPartnerId(ids, me, b.getRequester()));
        vendorBookingRepository.findByRequesterOrderByIdDesc(me).forEach(b -> addPartnerId(ids, me, b.getVendor()));

        // Event Professional Bookings & Opportunity Applications (Organizer <-> Professional)
        profBookingRepository.findByOrganizerOrderByIdDesc(me).forEach(b -> addPartnerId(ids, me, b.getProfessional()));
        profBookingRepository.findByProfessionalOrderByIdDesc(me).forEach(b -> addPartnerId(ids, me, b.getOrganizer()));
        eventOppAppRepository.findByOrganizerOrderByIdDesc(me).forEach(a -> addPartnerId(ids, me, a.getProfessional()));
        eventOppAppRepository.findByProfessionalOrderByIdDesc(me).forEach(a -> addPartnerId(ids, me, a.getOrganizer()));

        // Brand Campaign Applications, Invitations & Participants (Brand <-> Professional)
        campaignAppRepository.findByBrandOrderByIdDesc(me).forEach(a -> addPartnerId(ids, me, a.getProfessional()));
        campaignAppRepository.findByProfessionalOrderByIdDesc(me).forEach(a -> addPartnerId(ids, me, a.getBrand()));
        campaignInvRepository.findByBrandOrderByIdDesc(me).forEach(i -> addPartnerId(ids, me, i.getProfessional()));
        campaignInvRepository.findByProfessionalOrderByIdDesc(me).forEach(i -> addPartnerId(ids, me, i.getBrand()));
        campaignPartRepository.findByBrandOrderByIdDesc(me).forEach(p -> addPartnerId(ids, me, p.getProfessional()));
        campaignPartRepository.findByProfessionalOrderByIdDesc(me).forEach(p -> addPartnerId(ids, me, p.getBrand()));

        // Casting Studio / Production House <-> Event Manager Production Coordination Requests
        if (me.getRole() == UserRole.CASTING && me.getEmail() != null) {
            castingCompanyRepository.findByCompanyEmailIgnoreCase(me.getEmail()).ifPresent(company ->
                    productionCoordinationRequestRepository.findByCompanyIdOrderByCreatedAtDescIdDesc(company.getId())
                            .forEach(r -> addPartnerId(ids, me, r.getEventManager())));
        }
        if (me.getRole() == UserRole.PRODUCTION_HOUSE && productionHouseRepository != null) {
            productionHouseRepository.findByUserAccountId(me.getId()).ifPresent(ph ->
                    productionCoordinationRequestRepository.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId())
                            .forEach(r -> addPartnerId(ids, me, r.getEventManager())));
        }
        if (me.getRole() == UserRole.EVENT_MANAGEMENT) {
            productionCoordinationRequestRepository.findByEventManagerIdOrderByCreatedAtDescIdDesc(me.getId())
                    .forEach(r -> {
                        try {
                            if (r.getProductionHouse() != null) {
                                addPartnerId(ids, me, r.getProductionHouse().getUserAccount());
                            } else if (r.getCompany() != null && r.getCompany().getCompanyEmail() != null) {
                                userAccountRepository.findByEmailAndRole(r.getCompany().getCompanyEmail(), UserRole.CASTING)
                                        .ifPresent(cu -> addPartnerId(ids, me, cu));
                            }
                        } catch (Exception ignored) {
                            // Ignore orphaned/detached lazy proxy references so chat stays available
                        }
                    });
        }

        // Users / Audience Manager Enquiries (User <-> Event Organizer)
        if (me.getRole() == UserRole.USER) {
            userAudienceBookingRepository.findByUserAccountOrderByIdDesc(me).forEach(b -> {
                if ("MANAGER_ENQUIRY".equalsIgnoreCase(b.getBookingType()) && b.getTargetId() != null) {
                    addPartnerId(ids, me, b.getTargetId());
                }
            });
        } else if (me.getRole() == UserRole.EVENT_MANAGEMENT) {
            userAudienceBookingRepository.findAll().stream()
                    .filter(b -> "MANAGER_ENQUIRY".equalsIgnoreCase(b.getBookingType()) && me.getId().equals(b.getTargetId()))
                    .forEach(b -> addPartnerId(ids, me, b.getUserAccount()));
        }

        // Investor <-> Casting Company (Investment Requests & Deals)
        if (me.getRole() == UserRole.INVESTOR) {
            Set<Long> companyIds = new LinkedHashSet<>();
            investmentRequestRepository.findByInvestorUserIdOrderByIdDesc(me.getId()).forEach(r -> companyIds.add(r.getCastingCompanyId()));
            investmentDealRepository.findByInvestorUserIdOrderByUpdatedAtDescIdDesc(me.getId()).forEach(d -> companyIds.add(d.getCastingCompanyId()));
            if (!companyIds.isEmpty()) {
                castingCompanyRepository.findAllById(companyIds).forEach(cc -> {
                    if (cc.getCompanyEmail() != null) {
                        userAccountRepository.findByEmailAndRole(cc.getCompanyEmail().trim().toLowerCase(), UserRole.CASTING)
                                .ifPresent(u -> addPartnerId(ids, me, u));
                    }
                });
            }
        } else if (me.getRole() == UserRole.CASTING && me.getEmail() != null) {
            castingCompanyRepository.findByCompanyEmailIgnoreCase(me.getEmail()).ifPresent(cc -> {
                investmentRequestRepository.findByCastingCompanyIdOrderByIdDesc(cc.getId())
                        .forEach(r -> addPartnerId(ids, me, r.getInvestorUserId()));
                investmentDealRepository.findByCastingCompanyIdOrderByUpdatedAtDescIdDesc(cc.getId())
                        .forEach(d -> addPartnerId(ids, me, d.getInvestorUserId()));
                // Casting <-> Professionals (Project Applications)
                List<Long> projIds = castingProjectRepository.findByCompanyIdOrderByPostedDateDescIdDesc(cc.getId())
                        .stream().map(CastingProject::getId).toList();
                if (!projIds.isEmpty()) {
                    projectApplicationRepository.findByProjectIdInOrderByAppliedAtDesc(projIds).forEach(app -> {
                        artistProfileRepository.findById(app.getArtistId()).ifPresent(ap -> {
                            if (ap.getEmail() != null) {
                                String emailNorm = ap.getEmail().trim().toLowerCase(Locale.ROOT);
                                userAccountRepository.findByEmailAndRole(emailNorm, UserRole.ACTOR)
                                        .or(() -> userAccountRepository.findByEmailAndRole(emailNorm, UserRole.INFLUENCER))
                                        .ifPresent(u -> addPartnerId(ids, me, u));
                            }
                        });
                    });
                }
            });
        } else if ((me.getRole() == UserRole.ACTOR || me.getRole() == UserRole.INFLUENCER) && me.getEmail() != null) {
            artistProfileRepository.findAllByEmailIgnoreCaseOrderByIdDesc(me.getEmail().trim()).forEach(ap -> {
                projectApplicationRepository.findByArtistIdOrderByAppliedAtDesc(ap.getId()).forEach(app -> {
                    castingProjectRepository.findById(app.getProjectId()).ifPresent(proj -> {
                        castingCompanyRepository.findById(proj.getCompanyId()).ifPresent(cc -> {
                            if (cc.getCompanyEmail() != null) {
                                userAccountRepository.findByEmailAndRole(cc.getCompanyEmail().trim().toLowerCase(), UserRole.CASTING)
                                        .ifPresent(u -> addPartnerId(ids, me, u));
                            }
                        });
                    });
                });
            });
        }

        // Admin can message any non-admin active user across all portals
        if (me.getRole() == UserRole.ADMIN) {
            userAccountRepository.findAll().stream()
                    .filter(u -> u.getRole() != null && u.getRole() != UserRole.ADMIN && !u.isSuspended())
                    .forEach(u -> ids.add(u.getId()));
        } else if (!supportTicketRepository.findByUserOrderByCreatedAtDesc(me).isEmpty()) {
            userAccountRepository.findByRoleInOrderByIdDesc(List.of(UserRole.ADMIN))
                    .forEach(adm -> addPartnerId(ids, me, adm));
        }

        return ids;
    }

    private static boolean isWorkflowRolePairAllowed(UserAccount me, UserAccount other) {
        if (me == null || other == null || me.getRole() == null || other.getRole() == null) {
            return true;
        }
        if (me.getRole() == UserRole.ADMIN || other.getRole() == UserRole.ADMIN) {
            return true;
        }
        boolean meCasting = me.getRole() == UserRole.CASTING;
        boolean otherCasting = other.getRole() == UserRole.CASTING;
        boolean meBlockedForCasting = me.getRole() == UserRole.BRAND || me.getRole() == UserRole.USER;
        boolean otherBlockedForCasting = other.getRole() == UserRole.BRAND || other.getRole() == UserRole.USER;
        return !((meCasting && otherBlockedForCasting) || (otherCasting && meBlockedForCasting));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listMessagingContacts(UserAccount me, String roleFilter, String q) {
        Set<Long> connectedIds = resolveWorkflowConnectedPartnerIds(me);
        if (connectedIds.isEmpty()) {
            return List.of();
        }
        String rNorm = norm(roleFilter);
        String qNorm = norm(q);
        return userAccountRepository.findAllById(connectedIds).stream()
                .filter(u -> !u.getId().equals(me.getId()))
                .filter(u -> !u.isSuspended())
                .filter(u -> me.getRole() == UserRole.ADMIN || u.getVerificationStatus() == VerificationStatus.APPROVED)
                .filter(u -> isWorkflowRolePairAllowed(me, u))
                .filter(u -> rNorm.isEmpty() || u.getRole().name().equalsIgnoreCase(rNorm))
                .filter(u -> qNorm.isEmpty()
                        || containsIgnoreCase(u.getFullName(), qNorm)
                        || containsIgnoreCase(u.getOrganizationName(), qNorm)
                        || containsIgnoreCase(u.getProfessionalCategory(), qNorm))
                .map(u -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", u.getId());
                    m.put("fullName", u.getFullName());
                    m.put("displayName", u.getOrganizationName() != null && !u.getOrganizationName().isBlank()
                            ? u.getOrganizationName() : u.getFullName());
                    m.put("role", u.getRole().name());
                    m.put("roleDisplay", u.getRole().getDisplayName());
                    m.put("category", u.getProfessionalCategory());
                    m.put("city", u.getCity());
                    m.put("workflowConnected", true);
                    return m;
                }).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getUnreadMessageCount(UserAccount me) {
        Set<Long> connectedIds = resolveWorkflowConnectedPartnerIds(me);
        long count = chatMessageRepository.findByRecipientAndReadFlagFalse(me).stream()
                .filter(m -> m.getSender() != null && connectedIds.contains(m.getSender().getId()))
                .count();
        return Map.of("unreadCount", count);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listConversations(UserAccount me) {
        Set<Long> connectedIds = resolveWorkflowConnectedPartnerIds(me);
        if (connectedIds.isEmpty()) {
            return List.of();
        }
        List<ChatMessage> all = chatMessageRepository.findAll().stream()
                .filter(m -> m.getSender().getId().equals(me.getId()) || m.getRecipient().getId().equals(me.getId()))
                .filter(m -> {
                    Long partnerId = m.getSender().getId().equals(me.getId()) ? m.getRecipient().getId() : m.getSender().getId();
                    return connectedIds.contains(partnerId);
                })
                .sorted(Comparator.comparing(ChatMessage::getSentAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(ChatMessage::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        Map<Long, Map<String, Object>> byPartner = new LinkedHashMap<>();
        for (ChatMessage m : all) {
            UserAccount partner = m.getSender().getId().equals(me.getId()) ? m.getRecipient() : m.getSender();
            Map<String, Object> entry = byPartner.get(partner.getId());
            if (entry == null) {
                entry = new LinkedHashMap<>();
                entry.put("partnerId", partner.getId());
                entry.put("partnerName", partner.getOrganizationName() != null && !partner.getOrganizationName().isBlank()
                        ? partner.getOrganizationName() : partner.getFullName());
                entry.put("partnerRole", partner.getRole().getDisplayName());
                String preview = (m.getMessageText() != null && !m.getMessageText().isBlank())
                        ? m.getMessageText()
                        : (m.getAttachmentFileName() != null && !m.getAttachmentFileName().isBlank() ? "📎 Attachment" : "");
                entry.put("lastMessage", preview);
                entry.put("lastSentAt", m.getSentAt() != null ? m.getSentAt().toString() : null);
                entry.put("lastMine", m.getSender().getId().equals(me.getId()));
                entry.put("lastRead", m.isReadFlag());
                entry.put("unreadCount", 0L);
                byPartner.put(partner.getId(), entry);
            }
            if (m.getRecipient().getId().equals(me.getId()) && !m.isReadFlag()) {
                entry.put("unreadCount", ((Long) entry.get("unreadCount")) + 1L);
            }
        }
        List<Map<String, Object>> result = new ArrayList<>(byPartner.values());
        result.sort((a, b) -> {
            long ua = ((Long) a.getOrDefault("unreadCount", 0L));
            long ub = ((Long) b.getOrDefault("unreadCount", 0L));
            if ((ua > 0) != (ub > 0)) return ua > 0 ? -1 : 1;
            String sa = (String) a.get("lastSentAt");
            String sb = (String) b.get("lastSentAt");
            if (sa != null && sb != null) return sb.compareTo(sa);
            if (sa != null) return -1;
            if (sb != null) return 1;
            return 0;
        });
        return result;
    }

    @Transactional
    public List<Map<String, Object>> getConversationWith(UserAccount me, Long partnerId) {
        Set<Long> connectedIds = resolveWorkflowConnectedPartnerIds(me);
        if (!connectedIds.contains(partnerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Chat is only available between users connected through an active workflow.");
        }
        UserAccount partner = userAccountRepository.findById(partnerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        List<ChatMessage> msgs = chatMessageRepository.findConversation(me, partner);
        List<ChatMessage> toMark = new ArrayList<>();
        for (ChatMessage m : msgs) {
            if (m.getRecipient().getId().equals(me.getId()) && !m.isReadFlag()) {
                m.setReadFlag(true);
                toMark.add(m);
            }
        }
        if (!toMark.isEmpty()) chatMessageRepository.saveAll(toMark);
        return msgs.stream().map(m -> toChatMap(m, me.getId())).toList();
    }

    private boolean isBlockedBetween(UserAccount a, UserAccount b) {
        if (networkConnectionRepository == null || a == null || b == null) return false;
        return networkConnectionRepository.findBetweenUsers(a, b).stream()
                .anyMatch(nc -> "BLOCKED".equalsIgnoreCase(nc.getStatus()));
    }

    @Transactional
    public Map<String, Object> sendMessageTo(UserAccount me, Long partnerId, Map<String, Object> body) {
        if (me.getId().equals(partnerId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot send a message to yourself.");
        }
        Long requestedSenderId = body == null ? null : toLong(body.get("senderId"));
        if (requestedSenderId != null && !requestedSenderId.equals(me.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Messages can only be sent from the currently logged-in account.");
        }
        if (me.getRole() != UserRole.ADMIN) {
            Set<Long> connectedIds = resolveWorkflowConnectedPartnerIds(me);
            if (!connectedIds.contains(partnerId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "You can only message users connected to you through an active workflow.");
            }
        }
        UserAccount recipient = userAccountRepository.findById(partnerId)
                .filter(u -> !u.isSuspended())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipient not found."));
        if (isBlockedBetween(me, recipient)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Messaging is blocked between these accounts.");
        }
        if (isBlockedBetween(me, recipient)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Messaging is blocked between these accounts.");
        }
        String text = requireNonBlank(str(body.get("messageText")), "messageText");
        if (text.length() > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message cannot exceed 1000 characters.");
        }

        ChatMessage msg = new ChatMessage();
        msg.setSender(me);
        msg.setRecipient(recipient);
        msg.setContextType(strOrDefault(body.get("contextType"), "GENERAL").toUpperCase());
        msg.setContextId(toLong(body.get("contextId")));
        msg.setMessageText(text);
        msg.setReadFlag(false);
        msg.setSentAt(LocalDateTime.now());
        ChatMessage saved = chatMessageRepository.save(msg);

        notificationRepository.save(new VendorNotification(
                recipient,
                "New Message from " + me.getFullName(),
                text.length() > 120 ? text.substring(0, 120) + "..." : text,
                "PLATFORM_MESSAGE",
                saved.getId()
        ));

        return toChatMap(saved, me.getId());
    }

    @Transactional
    public Map<String, Object> sendAttachmentMessageTo(
            UserAccount me, Long partnerId, String captionRaw, MultipartFile file) {
        if (me.getId().equals(partnerId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot send a message to yourself.");
        }
        Set<Long> connectedIds = resolveWorkflowConnectedPartnerIds(me);
        if (!connectedIds.contains(partnerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You can only send files to users connected to you through an active workflow.");
        }
        UserAccount recipient = userAccountRepository.findById(partnerId)
                .filter(u -> !u.isSuspended())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipient not found."));
        if (isBlockedBetween(me, recipient)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Messaging is blocked between these accounts.");
        }

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select an image or PDF file to send.");
        }
        if (file.getSize() > MAX_CHAT_FILE_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File size cannot exceed 10 MB.");
        }

        String origName = file.getOriginalFilename() == null ? "attachment" : Paths.get(file.getOriginalFilename()).getFileName().toString();
        String lower = origName.toLowerCase(Locale.ROOT);
        int dot = lower.lastIndexOf('.');
        String ext = dot >= 0 ? lower.substring(dot) : "";
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);

        String attachmentType;
        if (ALLOWED_IMAGE_EXT.contains(ext) || contentType.startsWith("image/")) {
            attachmentType = "IMAGE";
            if (ext.isEmpty()) ext = ".png";
        } else if (".pdf".equals(ext) || "application/pdf".equals(contentType)) {
            attachmentType = "PDF";
            if (ext.isEmpty()) ext = ".pdf";
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only images (JPG, PNG, WEBP, GIF) and PDF files are allowed.");
        }

        String caption = captionRaw == null ? "" : captionRaw.trim();
        if (caption.length() > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Caption cannot exceed 1000 characters.");
        }

        String storedName = UUID.randomUUID() + ext;
        try {
            Files.createDirectories(CHAT_UPLOAD_DIR);
            Path target = CHAT_UPLOAD_DIR.resolve(storedName).normalize();
            if (!target.startsWith(CHAT_UPLOAD_DIR)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file path.");
            }
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store attachment.");
        }

        ChatMessage msg = new ChatMessage();
        msg.setSender(me);
        msg.setRecipient(recipient);
        msg.setContextType("GENERAL");
        msg.setMessageText(caption);
        msg.setAttachmentFileName(storedName);
        msg.setAttachmentOriginalName(origName);
        msg.setAttachmentContentType(contentType.isBlank()
                ? ("PDF".equals(attachmentType) ? "application/pdf" : "image/png")
                : contentType);
        msg.setAttachmentType(attachmentType);
        msg.setReadFlag(false);
        msg.setSentAt(LocalDateTime.now());
        ChatMessage saved = chatMessageRepository.save(msg);

        String notifText = caption.isEmpty()
                ? ("Sent " + ("PDF".equals(attachmentType) ? "a PDF: " : "an image: ") + origName)
                : caption;
        notificationRepository.save(new VendorNotification(
                recipient,
                "New Message from " + me.getFullName(),
                notifText.length() > 120 ? notifText.substring(0, 120) + "..." : notifText,
                "PLATFORM_MESSAGE",
                saved.getId()
        ));

        return toChatMap(saved, me.getId());
    }

    public ResponseEntity<Resource> loadChatAttachment(UserAccount me, Long messageId) {
        ChatMessage msg = chatMessageRepository.findById(messageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attachment not found."));
        boolean isParticipant = msg.getSender().getId().equals(me.getId()) || msg.getRecipient().getId().equals(me.getId());
        if (!isParticipant) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to this attachment.");
        }
        if (msg.getAttachmentFileName() == null || msg.getAttachmentFileName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No attachment on this message.");
        }
        try {
            Path filePath = CHAT_UPLOAD_DIR.resolve(msg.getAttachmentFileName()).normalize();
            if (!filePath.startsWith(CHAT_UPLOAD_DIR) || !Files.exists(filePath)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Attachment file not found.");
            }
            Resource resource = new UrlResource(filePath.toUri());
            String ct = msg.getAttachmentContentType() != null ? msg.getAttachmentContentType() : MediaType.APPLICATION_OCTET_STREAM_VALUE;
            String safeOrig = msg.getAttachmentOriginalName() == null ? "attachment" : msg.getAttachmentOriginalName().replace("\"", "");
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(ct))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + safeOrig + "\"")
                    .body(resource);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not read attachment.");
        }
    }

    // ==================== 3. SHARED REVIEWS & RATINGS ====================

    public Map<String, Object> listReviews(String targetTypeRaw, Long targetId) {
        String targetType = requireNonBlank(targetTypeRaw, "targetType").toUpperCase();
        if (targetId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "targetId is required.");
        List<BookingReview> list = reviewRepository.findByTargetTypeAndTargetIdOrderByIdDesc(targetType, targetId);
        double avg = list.stream().mapToInt(BookingReview::getRating).average().orElse(0.0);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("targetType", targetType);
        res.put("targetId", targetId);
        res.put("reviewCount", list.size());
        res.put("averageRating", Math.round(avg * 10.0) / 10.0);
        res.put("reviews", list.stream().map(this::toReviewMap).toList());
        return res;
    }

    public List<Map<String, Object>> listMyReviews(UserAccount me) {
        return reviewRepository.findByReviewerOrderByIdDesc(me).stream().map(this::toReviewMap).toList();
    }

    @Transactional
    public Map<String, Object> submitReview(UserAccount me, Map<String, Object> body) {
        String targetType = requireNonBlank(str(body.get("targetType")), "targetType").toUpperCase();
        Long bookingId = toLong(body.get("bookingId"));
        if (bookingId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "bookingId is required.");
        Integer rating = toNullableInt(body.get("rating"));
        if (rating == null || rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5.");
        }
        String title = requireNonBlank(str(body.get("title")), "Review title");
        String description = trimOrNull(str(body.get("description")));

        if (reviewRepository.existsByReviewerAndTargetTypeAndBookingId(me, targetType, bookingId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reviewed this completed booking.");
        }

        Long targetId;
        switch (targetType) {
            case "VENUE" -> {
                VenueBooking vb = venueBookingRepository.findById(bookingId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue booking not found."));
                if (!"COMPLETED".equalsIgnoreCase(vb.getStatus())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Reviews can only be submitted after booking completion.");
                }
                if (vb.getRequester() == null || !vb.getRequester().getId().equals(me.getId())) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the booking requester can review this venue booking.");
                }
                targetId = vb.getVenue().getId();
            }
            case "SERVICE_VENDOR" -> {
                CategoryVendorBooking cb = categoryVendorBookingRepository.findById(bookingId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service vendor booking not found."));
                if (!"COMPLETED".equalsIgnoreCase(cb.getStatus())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Reviews can only be submitted after booking completion.");
                }
                if (cb.getOrganizer() == null || !cb.getOrganizer().getId().equals(me.getId())) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the booking client can review this service vendor booking.");
                }
                targetId = cb.getVendor().getId();
            }
            case "PROFESSIONAL" -> {
                EventProfessionalBooking pb = profBookingRepository.findById(bookingId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Professional booking not found."));
                if (!"COMPLETED".equalsIgnoreCase(pb.getStatus())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Reviews can only be submitted after booking completion.");
                }
                if (!pb.getOrganizer().getId().equals(me.getId())) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the event organizer can review this professional booking.");
                }
                targetId = pb.getProfessional().getId();
            }
            case "EVENT" -> {
                EventProfessionalBooking pb = profBookingRepository.findById(bookingId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event booking not found."));
                if (!pb.getProfessional().getId().equals(me.getId())) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the booked professional can rate and review this completed event.");
                }
                boolean bookingDone = "COMPLETED".equalsIgnoreCase(pb.getStatus());
                boolean eventDoneWithConfirmedBooking = pb.getEvent() != null
                        && "COMPLETED".equalsIgnoreCase(pb.getEvent().getStatus())
                        && ("ACCEPTED".equalsIgnoreCase(pb.getStatus()) || "CONFIRMED".equalsIgnoreCase(pb.getStatus()));
                if (!bookingDone && !eventDoneWithConfirmedBooking) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Event feedback can only be submitted after event completion.");
                }
                targetId = pb.getEvent().getId();
            }
            case "MOVIE" -> {
                ProjectApplication app = projectApplicationRepository.findById(bookingId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie project application not found."));
                ArtistProfile artist = artistProfileRepository.findByEmailIgnoreCase(me.getEmail())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Professional profile required to submit movie feedback."));
                if (!app.getArtistId().equals(artist.getId())) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the selected professional can rate and review this completed movie project.");
                }
                CastingProject project = castingProjectRepository.findById(app.getProjectId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie casting project not found."));
                boolean selectedOrDone = "SELECTED".equalsIgnoreCase(app.getStatus()) || "COMPLETED".equalsIgnoreCase(app.getStatus());
                boolean projectCompleted = "COMPLETED".equalsIgnoreCase(project.getStatus())
                        || "Completed".equalsIgnoreCase(project.getProjectStage())
                        || "COMPLETED".equalsIgnoreCase(app.getStatus());
                if (!selectedOrDone || !projectCompleted) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Movie ratings and feedback can only be submitted after project completion.");
                }
                targetId = project.getId();
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unsupported targetType. Use VENUE, SERVICE_VENDOR, PROFESSIONAL, EVENT, or MOVIE.");
        }

        BookingReview review = new BookingReview();
        review.setReviewer(me);
        review.setTargetType(targetType);
        review.setTargetId(targetId);
        review.setBookingId(bookingId);
        review.setRating(rating);
        review.setTitle(title);
        review.setDescription(description);
        review.setCreatedAt(LocalDateTime.now());
        BookingReview saved = reviewRepository.save(review);

        auditLogService.record(me, "SUBMIT_BOOKING_REVIEW", MODULE, saved.getId(), null, "CREATED",
                "Submitted " + rating + "-star review for " + targetType + " #" + targetId);
        return toReviewMap(saved);
    }

    // ==================== 4. SUPPORT TICKETS & HELP CENTER ====================

    public List<Map<String, Object>> listSupportTickets(UserAccount actor, String status, String category) {
        String st = norm(status);
        String cat = norm(category);
        List<SupportTicket> raw = actor.getRole() == UserRole.ADMIN
                ? supportTicketRepository.findAllByOrderByCreatedAtDesc()
                : supportTicketRepository.findByUserOrderByCreatedAtDesc(actor);
        return raw.stream()
                .filter(t -> st.isEmpty() || t.getStatus().equalsIgnoreCase(st))
                .filter(t -> cat.isEmpty() || (t.getCategory() != null && t.getCategory().equalsIgnoreCase(cat)))
                .map(t -> toTicketMap(t, false))
                .toList();
    }

    @Transactional
    public Map<String, Object> createSupportTicket(UserAccount user, Map<String, Object> body) {
        String subject = requireNonBlank(str(body.get("subject")), "Subject");
        String description = requireNonBlank(str(body.get("description")), "Description");
        String category = strOrDefault(body.get("category"), "GENERAL").toUpperCase();
        String priority = strOrDefault(body.get("priority"), "MEDIUM").toUpperCase();
        if (!Set.of("LOW", "MEDIUM", "HIGH", "URGENT").contains(priority)) priority = "MEDIUM";

        SupportTicket t = new SupportTicket();
        t.setTicketCode("TKT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        t.setUser(user);
        t.setSubject(subject);
        t.setDescription(description);
        t.setCategory(category);
        t.setPriority(priority);
        t.setStatus("OPEN");
        t.setCreatedAt(LocalDateTime.now());
        t.setUpdatedAt(LocalDateTime.now());
        SupportTicket saved = supportTicketRepository.save(t);

        auditLogService.record(user, "CREATE_SUPPORT_TICKET", MODULE, saved.getId(), null, "OPEN",
                "Created support ticket " + saved.getTicketCode() + ": " + subject);

        userAccountRepository.findByRoleInOrderByIdDesc(List.of(UserRole.ADMIN)).forEach(admin ->
                notificationRepository.save(new VendorNotification(
                        admin,
                        "New Support Ticket (" + saved.getTicketCode() + ")",
                        user.getFullName() + " (" + user.getRole().getDisplayName() + "): " + subject,
                        "SUPPORT_TICKET_OPEN",
                        saved.getId()
                )));
        return toTicketMap(saved, true);
    }

    public Map<String, Object> getSupportTicket(UserAccount actor, Long id) {
        SupportTicket t = supportTicketRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Support ticket not found."));
        if (actor.getRole() != UserRole.ADMIN && !t.getUser().getId().equals(actor.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot access another user's support ticket.");
        }
        return toTicketMap(t, true);
    }

    @Transactional
    public Map<String, Object> replyToTicket(UserAccount actor, Long id, Map<String, Object> body) {
        SupportTicket t = supportTicketRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Support ticket not found."));
        if (actor.getRole() != UserRole.ADMIN && !t.getUser().getId().equals(actor.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot reply to another user's support ticket.");
        }
        String msg = requireNonBlank(str(body.get("message")), "Reply message");

        SupportTicketReply reply = new SupportTicketReply();
        reply.setTicket(t);
        reply.setSender(actor);
        reply.setMessage(msg);
        reply.setCreatedAt(LocalDateTime.now());
        supportTicketReplyRepository.save(reply);

        if (actor.getRole() == UserRole.ADMIN) {
            t.setAdminResponse(msg.length() > 500 ? msg.substring(0, 500) : msg);
            if ("OPEN".equals(t.getStatus())) t.setStatus("IN_PROGRESS");
            notificationRepository.save(new VendorNotification(
                    t.getUser(),
                    "Support Ticket Reply (" + (t.getTicketCode() != null ? t.getTicketCode() : "#" + t.getId()) + ")",
                    "Admin replied: " + (msg.length() > 120 ? msg.substring(0, 120) + "..." : msg),
                    "SUPPORT_TICKET_REPLY",
                    t.getId()
            ));
        }
        t.setUpdatedAt(LocalDateTime.now());
        SupportTicket saved = supportTicketRepository.save(t);
        if (actor.getRole() != UserRole.ADMIN && userDashboardFlowService != null) {
            userDashboardFlowService.notifyAdminsOfSupportReply(saved, actor, msg);
        }
        auditLogService.record(actor, "SUPPORT_TICKET_REPLY", MODULE, saved.getId(), saved.getStatus(), saved.getStatus(),
                actor.getFullName() + " replied to ticket #" + saved.getId());
        return toTicketMap(saved, true);
    }

    @Transactional
    public Map<String, Object> updateTicketStatus(UserAccount admin, Long id, Map<String, Object> body) {
        SupportTicket t = supportTicketRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Support ticket not found."));
        String next = strOrDefault(body.get("status"), "").toUpperCase();
        if (!TICKET_STATUSES.contains(next)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid ticket status.");
        }
        String prev = t.getStatus();
        t.setStatus(next);
        String resp = trimOrNull(str(body.get("adminResponse")));
        if (resp != null) t.setAdminResponse(resp);
        t.setUpdatedAt(LocalDateTime.now());
        SupportTicket saved = supportTicketRepository.save(t);

        auditLogService.record(admin, "SUPPORT_TICKET_STATUS", MODULE, saved.getId(), prev, next,
                "Admin updated ticket #" + saved.getId() + " to " + next);

        notificationRepository.save(new VendorNotification(
                saved.getUser(),
                "Support Ticket " + next + " (" + (saved.getTicketCode() != null ? saved.getTicketCode() : "#" + saved.getId()) + ")",
                "Your support ticket \"" + saved.getSubject() + "\" is now " + next + (resp != null ? ": " + resp : ""),
                "SUPPORT_TICKET_" + next,
                saved.getId()
        ));
        return toTicketMap(saved, true);
    }

    // ==================== 5. PROFILE & ACCOUNT PREFERENCES ====================

    public Map<String, Object> getOwnProfile(UserAccount user) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", user.getId());
        m.put("fullName", user.getFullName());
        m.put("email", user.getEmail());
        m.put("role", user.getRole().name());
        m.put("roleDisplay", user.getRole().getDisplayName());
        m.put("professionalCategory", user.getProfessionalCategory());
        m.put("experienceCategory", user.getExperienceCategory());
        m.put("organizationName", user.getOrganizationName());
        m.put("phone", user.getPhone());
        m.put("city", user.getCity());
        m.put("portfolioOrBio", user.getPortfolioOrBio());
        m.put("verificationStatus", user.getVerificationStatus() != null ? user.getVerificationStatus().name() : "PENDING");
        m.put("suspended", user.isSuspended());
        PortalBridgeService.populateReferralFields(user, userAccountRepository, m);
        return m;
    }

    @Transactional
    public Map<String, Object> updateOwnProfile(UserAccount user, Map<String, Object> body) {
        if (body.containsKey("fullName") && isNotBlank(str(body.get("fullName")))) {
            user.setFullName(str(body.get("fullName")).trim());
        }
        if (body.containsKey("phone")) user.setPhone(trimOrNull(str(body.get("phone"))));
        if (body.containsKey("city")) user.setCity(trimOrNull(str(body.get("city"))));
        if (body.containsKey("portfolioOrBio")) user.setPortfolioOrBio(trimOrNull(str(body.get("portfolioOrBio"))));
        if (body.containsKey("organizationName")) user.setOrganizationName(trimOrNull(str(body.get("organizationName"))));
        UserAccount saved = userAccountRepository.save(user);
        auditLogService.record(saved, "UPDATE_OWN_PROFILE", MODULE, saved.getId(), null, "UPDATED",
                "User updated own profile settings");
        return getOwnProfile(saved);
    }

    @Transactional
    public Map<String, Object> changeOwnPassword(UserAccount user, Map<String, Object> body) {
        String current = requireNonBlank(str(body.get("currentPassword")), "currentPassword");
        String next = requireNonBlank(str(body.get("newPassword")), "newPassword");
        if (!Objects.equals(user.getPassword(), current)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (next.length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must be at least 6 characters.");
        }
        user.setPassword(next);
        userAccountRepository.save(user);
        auditLogService.record(user, "CHANGE_PASSWORD", MODULE, user.getId(), null, "UPDATED",
                "User changed account password");
        return Map.of("success", true, "message", "Password updated successfully.");
    }

    // ==================== MAPPERS & HELPERS ====================

    private Map<String, Object> toNotificationMap(VendorNotification n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", n.getId());
        m.put("title", n.getTitle());
        m.put("message", n.getMessage());
        m.put("type", n.getType());
        m.put("referenceId", n.getReferenceId());
        m.put("read", n.isReadFlag());
        m.put("createdAt", n.getCreatedAt() != null ? n.getCreatedAt().toString() : null);
        return m;
    }

    private Map<String, Object> toChatMap(ChatMessage m, Long myId) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", m.getId());
        map.put("senderId", m.getSender().getId());
        map.put("senderName", m.getSender().getFullName());
        map.put("recipientId", m.getRecipient().getId());
        map.put("recipientName", m.getRecipient().getFullName());
        map.put("contextType", m.getContextType());
        map.put("contextId", m.getContextId());
        map.put("messageText", m.getMessageText());
        map.put("read", m.isReadFlag());
        map.put("mine", m.getSender().getId().equals(myId));
        map.put("sentAt", m.getSentAt() != null ? m.getSentAt().toString() : null);
        if (m.getAttachmentFileName() != null && !m.getAttachmentFileName().isBlank()) {
            map.put("attachmentType", m.getAttachmentType());
            map.put("attachmentName", m.getAttachmentOriginalName());
            map.put("attachmentContentType", m.getAttachmentContentType());
            map.put("attachmentUrl", "/api/platform/messages/attachment/" + m.getId());
        }
        return map;
    }

    private Map<String, Object> toReviewMap(BookingReview r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("reviewerId", r.getReviewer().getId());
        m.put("reviewerName", r.getReviewer().getFullName());
        m.put("targetType", r.getTargetType());
        m.put("targetId", r.getTargetId());
        m.put("bookingId", r.getBookingId());
        m.put("rating", r.getRating());
        m.put("title", r.getTitle());
        m.put("description", r.getDescription());
        m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : null);
        return m;
    }

    private Map<String, Object> toTicketMap(SupportTicket t, boolean includeReplies) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("ticketCode", t.getTicketCode() != null ? t.getTicketCode() : "TKT-" + t.getId());
        m.put("userId", t.getUser().getId());
        m.put("userName", t.getUser().getFullName());
        m.put("userRole", t.getUser().getRole().getDisplayName());
        m.put("subject", t.getSubject());
        m.put("description", t.getDescription());
        m.put("category", t.getCategory() != null ? t.getCategory() : "GENERAL");
        m.put("priority", t.getPriority() != null ? t.getPriority() : "MEDIUM");
        m.put("status", t.getStatus());
        m.put("adminResponse", t.getAdminResponse());
        m.put("createdAt", t.getCreatedAt() != null ? t.getCreatedAt().toString() : null);
        m.put("updatedAt", t.getUpdatedAt() != null ? t.getUpdatedAt().toString() : null);
        if (includeReplies) {
            m.put("replies", supportTicketReplyRepository.findByTicketOrderByCreatedAtAsc(t).stream().map(r -> {
                Map<String, Object> rm = new LinkedHashMap<>();
                rm.put("id", r.getId());
                rm.put("senderId", r.getSender().getId());
                rm.put("senderName", r.getSender().getFullName());
                rm.put("senderRole", r.getSender().getRole().getDisplayName());
                rm.put("message", r.getMessage());
                rm.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : null);
                return rm;
            }).toList());
        }
        return m;
    }

    private String requireNonBlank(String val, String field) {
        if (val == null || val.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " is required.");
        return val.trim();
    }
    private String str(Object o) { return o == null ? null : String.valueOf(o); }
    private String strOrDefault(Object o, String def) {
        String s = str(o);
        return (s == null || s.isBlank()) ? def : s.trim();
    }
    private String trimOrNull(String s) { return (s == null || s.trim().isEmpty()) ? null : s.trim(); }
    private boolean isNotBlank(String s) { return s != null && !s.isBlank(); }
    private String norm(String s) { return s == null ? "" : s.trim().toLowerCase(); }
    private boolean containsIgnoreCase(String hay, String needle) { return hay != null && hay.toLowerCase().contains(needle); }
    private Long toLong(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return Long.parseLong(String.valueOf(o).trim()); } catch (Exception e) { return null; }
    }
    private Integer toNullableInt(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return Integer.parseInt(String.valueOf(o).trim()); } catch (Exception e) { return null; }
    }
}
