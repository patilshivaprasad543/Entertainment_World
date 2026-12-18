package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import in.sp.main.entity.ArtistContract;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class AdminMonitoringService {

    private final UserAccountRepository userAccountRepository;
    private final EventRepository eventRepository;
    private final EventExpenseRepository eventExpenseRepository;
    private final EventProfessionalBookingRepository profBookingRepository;
    private final EventPaymentRecordRepository eventPaymentRepository;
    private final VenueRepository venueRepository;
    private final VenueEnquiryRepository venueEnquiryRepository;
    private final VenueQuotationRepository venueQuotationRepository;
    private final VenueBookingRepository venueBookingRepository;
    private final CategoryVendorProfileRepository catVendorProfileRepository;
    private final CategoryVendorServiceItemRepository catServiceRepository;
    private final CategoryVendorBookingRepository catBookingRepository;
    private final CategoryVendorQuotationRepository catQuotationRepository;
    private final CategoryVendorInvoiceRepository catInvoiceRepository;
    private final PlatformContractRepository platformContractRepository;
    private final PlatformPaymentRecordRepository platformPaymentRepository;
    private final UserSubscriptionRepository userSubscriptionRepository;
    private final VendorNotificationRepository notificationRepository;
    private final AuditLogService auditLogService;

    // Read-only aggregation of in.sp.main Casting Productions module
    private final CastingCompanyRepository castingCompanyRepository;
    private final CastingProjectRepository castingProjectRepository;
    private final ProjectApplicationRepository castingApplicationRepository;
    private final AuditionScheduleRepository auditionScheduleRepository;
    private final ArtistContractRepository artistContractRepository;
    private final ProductionExpenseRepository productionExpenseRepository;

    // Phase 7 Brand Campaign monitoring
    private final BrandCampaignRepository brandCampaignRepository;
    private final CampaignParticipantRepository campaignParticipantRepository;
    private final CampaignDeliverableRepository campaignDeliverableRepository;
    private final PortalBridgeService portalBridgeService;
    private final RazorpayPaymentTransactionRepository razorpayTransactionRepository;

    @Autowired(required = false) private UserAudienceBookingRepository audienceBookingRepository;
    @Autowired(required = false) private UserMovieDownloadRecordRepository movieDownloadRecordRepository;
    @Autowired(required = false) private ProfessionalVideoRepository professionalVideoRepository;
    @Autowired(required = false) private BrandPromotionRequestRepository brandPromotionRequestRepository;
    @Autowired(required = false) private InfluencerPromotionRequestRepository influencerPromotionRequestRepository;
    @Autowired(required = false) private FundraisingRequestRepository fundraisingRequestRepository;
    @Autowired(required = false) private InvestmentDealRepository investmentDealRepository;
    @Autowired(required = false) private EmailOtpService emailOtpService;

    public AdminMonitoringService(
            UserAccountRepository userAccountRepository,
            EventRepository eventRepository,
            EventExpenseRepository eventExpenseRepository,
            EventProfessionalBookingRepository profBookingRepository,
            EventPaymentRecordRepository eventPaymentRepository,
            VenueRepository venueRepository,
            VenueEnquiryRepository venueEnquiryRepository,
            VenueQuotationRepository venueQuotationRepository,
            VenueBookingRepository venueBookingRepository,
            CategoryVendorProfileRepository catVendorProfileRepository,
            CategoryVendorServiceItemRepository catServiceRepository,
            CategoryVendorBookingRepository catBookingRepository,
            CategoryVendorQuotationRepository catQuotationRepository,
            CategoryVendorInvoiceRepository catInvoiceRepository,
            PlatformContractRepository platformContractRepository,
            PlatformPaymentRecordRepository platformPaymentRepository,
            UserSubscriptionRepository userSubscriptionRepository,
            VendorNotificationRepository notificationRepository,
            AuditLogService auditLogService,
            CastingCompanyRepository castingCompanyRepository,
            CastingProjectRepository castingProjectRepository,
            ProjectApplicationRepository castingApplicationRepository,
            AuditionScheduleRepository auditionScheduleRepository,
            ArtistContractRepository artistContractRepository,
            ProductionExpenseRepository productionExpenseRepository,
            BrandCampaignRepository brandCampaignRepository,
            CampaignParticipantRepository campaignParticipantRepository,
            CampaignDeliverableRepository campaignDeliverableRepository,
            PortalBridgeService portalBridgeService,
            RazorpayPaymentTransactionRepository razorpayTransactionRepository
    ) {
        this.userAccountRepository = userAccountRepository;
        this.eventRepository = eventRepository;
        this.eventExpenseRepository = eventExpenseRepository;
        this.profBookingRepository = profBookingRepository;
        this.eventPaymentRepository = eventPaymentRepository;
        this.venueRepository = venueRepository;
        this.venueEnquiryRepository = venueEnquiryRepository;
        this.venueQuotationRepository = venueQuotationRepository;
        this.venueBookingRepository = venueBookingRepository;
        this.catVendorProfileRepository = catVendorProfileRepository;
        this.catServiceRepository = catServiceRepository;
        this.catBookingRepository = catBookingRepository;
        this.catQuotationRepository = catQuotationRepository;
        this.catInvoiceRepository = catInvoiceRepository;
        this.platformContractRepository = platformContractRepository;
        this.platformPaymentRepository = platformPaymentRepository;
        this.userSubscriptionRepository = userSubscriptionRepository;
        this.notificationRepository = notificationRepository;
        this.auditLogService = auditLogService;
        this.castingCompanyRepository = castingCompanyRepository;
        this.castingProjectRepository = castingProjectRepository;
        this.castingApplicationRepository = castingApplicationRepository;
        this.auditionScheduleRepository = auditionScheduleRepository;
        this.artistContractRepository = artistContractRepository;
        this.productionExpenseRepository = productionExpenseRepository;
        this.brandCampaignRepository = brandCampaignRepository;
        this.campaignParticipantRepository = campaignParticipantRepository;
        this.campaignDeliverableRepository = campaignDeliverableRepository;
        this.portalBridgeService = portalBridgeService;
        this.razorpayTransactionRepository = razorpayTransactionRepository;
    }

    public Map<String, Object> getOverview() {
        List<UserAccount> users = userAccountRepository.findAll().stream()
                .filter(u -> u.getRole() != null && u.getRole() != UserRole.ADMIN)
                .toList();
        List<Event> events = eventRepository.findAll();
        List<VenueBooking> venueBookings = venueBookingRepository.findAll();
        List<CategoryVendorBooking> catBookings = catBookingRepository.findAll();
        List<EventProfessionalBooking> profBookings = profBookingRepository.findAll();
        List<PlatformPaymentRecord> platformPayments = platformPaymentRepository.findAll();
        List<UserSubscription> subscriptions = userSubscriptionRepository.findAll();
        List<UserAudienceBooking> audienceBookings = audienceBookingRepository != null
                ? audienceBookingRepository.findAll() : List.of();
        long downloadRecordsCount = movieDownloadRecordRepository != null ? movieDownloadRecordRepository.count() : 0L;
        long profVideosCount = professionalVideoRepository != null ? professionalVideoRepository.count() : 0L;
        long brandPromoReqCount = brandPromotionRequestRepository != null ? brandPromotionRequestRepository.count() : 0L;
        long moviePromoReqCount = influencerPromotionRequestRepository != null ? influencerPromotionRequestRepository.count() : 0L;
        long fundraisingReqCount = fundraisingRequestRepository != null ? fundraisingRequestRepository.count() : 0L;
        long approvedFundraisingCount = fundraisingRequestRepository != null
                ? fundraisingRequestRepository.findAll().stream().filter(f -> "APPROVED".equalsIgnoreCase(f.getStatus())).count() : 0L;
        long investmentDealsCount = investmentDealRepository != null ? investmentDealRepository.count() : 0L;

        long totalUsers = users.size();
        long professionals = users.stream().filter(u -> u.getRole() == UserRole.ACTOR).count();
        long influencers = users.stream().filter(u -> u.getRole() == UserRole.INFLUENCER).count();
        long audienceUsers = users.stream().filter(u -> u.getRole() == UserRole.USER).count();
        long vendors = users.stream().filter(u -> u.getRole() == UserRole.VENDOR).count();
        long organizers = users.stream().filter(u -> u.getRole() == UserRole.EVENT_MANAGEMENT).count();
        long casting = users.stream().filter(u -> u.getRole() == UserRole.CASTING).count();
        long brands = users.stream().filter(u -> u.getRole() == UserRole.BRAND).count();
        long investors = users.stream().filter(u -> u.getRole() == UserRole.INVESTOR).count();
        long suspended = users.stream().filter(UserAccount::isSuspended).count();
        long active = totalUsers - suspended;
        long pendingVer = users.stream().filter(u -> u.getVerificationStatus() == VerificationStatus.PENDING).count();
        long approvedVer = users.stream().filter(u -> u.getVerificationStatus() == null || u.getVerificationStatus() == VerificationStatus.APPROVED).count();
        long rejectedVer = users.stream().filter(u -> u.getVerificationStatus() == VerificationStatus.REJECTED).count();

        long activeEvents = events.stream().filter(e -> "PUBLISHED".equalsIgnoreCase(e.getStatus()) || "IN_PROGRESS".equalsIgnoreCase(e.getStatus()) || "ONGOING".equalsIgnoreCase(e.getStatus())).count();
        long completedEvents = events.stream().filter(e -> "COMPLETED".equalsIgnoreCase(e.getStatus())).count();
        long passPublishedEvents = events.stream().filter(Event::isPassesPublished).count();
        long userEventPassCount = audienceBookings.stream().filter(b -> "EVENT_PASS".equalsIgnoreCase(b.getBookingType())).count();
        long userEnquiryCount = audienceBookings.stream().filter(b -> "MANAGER_ENQUIRY".equalsIgnoreCase(b.getBookingType())).count();

        long totalBookings = venueBookings.size() + catBookings.size() + profBookings.size();
        long confirmedBookings = venueBookings.stream().filter(b -> "CONFIRMED".equalsIgnoreCase(b.getStatus()) || "COMPLETED".equalsIgnoreCase(b.getStatus())).count()
                + catBookings.stream().filter(b -> "CONFIRMED".equalsIgnoreCase(b.getStatus()) || "COMPLETED".equalsIgnoreCase(b.getStatus())).count()
                + profBookings.stream().filter(b -> "CONFIRMED".equalsIgnoreCase(b.getStatus()) || "COMPLETED".equalsIgnoreCase(b.getStatus())).count();
        long cancelledBookings = venueBookings.stream().filter(b -> "CANCELLED".equalsIgnoreCase(b.getStatus())).count()
                + catBookings.stream().filter(b -> "CANCELLED".equalsIgnoreCase(b.getStatus())).count()
                + profBookings.stream().filter(b -> "CANCELLED".equalsIgnoreCase(b.getStatus())).count();

        BigDecimal recordedPaid = platformPayments.stream()
                .map(PlatformPaymentRecord::getPaidAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal recordedPending = platformPayments.stream()
                .map(PlatformPaymentRecord::getPendingAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal subscriptionRevenue = subscriptions.stream()
                .filter(s -> "ACTIVE".equalsIgnoreCase(s.getStatus()))
                .filter(s -> s.getUser() != null && s.getUser().getRole() != UserRole.ADMIN)
                .map(s -> s.getPlan() != null && s.getPlan().getMonthlyPrice() != null ? s.getPlan().getMonthlyPrice() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalUsers", totalUsers);
        out.put("professionalsCount", professionals);
        out.put("influencersCount", influencers);
        out.put("audienceUsersCount", audienceUsers);
        out.put("vendorsCount", vendors);
        out.put("organizersCount", organizers);
        out.put("castingCount", casting);
        out.put("brandsCount", brands);
        out.put("investorsCount", investors);
        out.put("activeUsers", active);
        out.put("suspendedUsers", suspended);
        out.put("pendingVerifications", pendingVer);
        out.put("approvedUsers", approvedVer);
        out.put("rejectedUsers", rejectedVer);

        long castingCompaniesTotal = castingCompanyRepository.count();
        long castingProjectsTotal = castingProjectRepository.count();
        long castingAppsTotal = castingApplicationRepository.count();
        long auditionsTotal = auditionScheduleRepository.count();
        long artistContractsTotal = artistContractRepository.count();
        long brandCampaignsTotal = brandCampaignRepository.count();
        long campaignParticipantsTotal = campaignParticipantRepository.count();
        long campaignDeliverablesTotal = campaignDeliverableRepository.count();
        long venuesTotal = venueRepository.count();
        long serviceVendorsTotal = catVendorProfileRepository.count();

        out.put("totalEvents", events.size());
        out.put("activeEvents", activeEvents);
        out.put("completedEvents", completedEvents);
        out.put("passPublishedEvents", passPublishedEvents);
        out.put("totalCastingProjects", castingProjectsTotal);
        out.put("totalCastingApplications", castingAppsTotal);
        out.put("totalBrandAccounts", brands);
        out.put("brandCampaignsCount", brandCampaignsTotal);
        out.put("totalEnquiries", venueEnquiryRepository.count() + catBookings.stream().filter(b -> "ENQUIRY".equalsIgnoreCase(b.getStatus())).count());
        out.put("totalQuotations", venueQuotationRepository.count() + catQuotationRepository.count());
        out.put("totalBookings", totalBookings);
        out.put("confirmedBookings", confirmedBookings);
        out.put("cancelledBookings", cancelledBookings);

        List<RazorpayPaymentTransaction> rzpTxs = razorpayTransactionRepository.findAll();
        long rzpPaidCount = rzpTxs.stream().filter(t -> "PAID".equalsIgnoreCase(t.getStatus())).count();
        BigDecimal rzpPaidVolume = rzpTxs.stream()
                .filter(t -> "PAID".equalsIgnoreCase(t.getStatus()))
                .map(RazorpayPaymentTransaction::getAmountInr)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        out.put("totalRecordedPayments", platformPayments.size() + eventPaymentRepository.count() + catInvoiceRepository.count() + rzpPaidCount);
        out.put("recordedPaidAmount", recordedPaid.add(rzpPaidVolume));
        out.put("recordedPendingAmount", recordedPending);
        out.put("subscriptionRevenue", subscriptionRevenue);
        out.put("razorpayTransactionsCount", rzpTxs.size());
        out.put("razorpayPaidCount", rzpPaidCount);
        out.put("razorpayPaidVolumeInr", rzpPaidVolume);
        out.put("paymentTrackingNote", "Live overview across all 8 platform portals (Admin excluded) with Razorpay & subscription telemetry.");

        List<UserRole> portalRoles = List.of(
                UserRole.USER,
                UserRole.ACTOR,
                UserRole.INFLUENCER,
                UserRole.CASTING,
                UserRole.BRAND,
                UserRole.EVENT_MANAGEMENT,
                UserRole.VENDOR,
                UserRole.INVESTOR
        );
        List<Map<String, Object>> portals = new ArrayList<>();
        for (UserRole role : portalRoles) {
            List<UserAccount> roleUsers = users.stream().filter(u -> u.getRole() == role).toList();
            long rTotal = roleUsers.size();
            long rSusp = roleUsers.stream().filter(UserAccount::isSuspended).count();
            long rActive = rTotal - rSusp;
            long rPend = roleUsers.stream().filter(u -> u.getVerificationStatus() == VerificationStatus.PENDING).count();
            long rRej = roleUsers.stream().filter(u -> u.getVerificationStatus() == VerificationStatus.REJECTED).count();
            long rApp = rTotal - rPend - rRej;
            List<UserSubscription> roleActiveSubs = subscriptions.stream()
                    .filter(s -> "ACTIVE".equalsIgnoreCase(s.getStatus()))
                    .filter(s -> s.getUser() != null && s.getUser().getRole() == role)
                    .toList();
            BigDecimal roleSubRev = roleActiveSubs.stream()
                    .map(s -> s.getPlan() != null && s.getPlan().getMonthlyPrice() != null ? s.getPlan().getMonthlyPrice() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("role", role.name());
            pm.put("portalName", role.getDisplayName());
            pm.put("totalAccounts", rTotal);
            pm.put("activeAccounts", rActive);
            pm.put("suspendedAccounts", rSusp);
            pm.put("approvedAccounts", rApp);
            pm.put("pendingAccounts", rPend);
            pm.put("rejectedAccounts", rRej);
            pm.put("activeSubscriptions", roleActiveSubs.size());
            pm.put("subscriptionRevenueInr", roleSubRev);

            Map<String, Object> domainMetrics = new LinkedHashMap<>();
            String monitorView = "users";
            switch (role) {
                case USER -> {
                    domainMetrics.put("Event Passes Booked", userEventPassCount);
                    domainMetrics.put("Manager Enquiries", userEnquiryCount);
                    domainMetrics.put("Movie Downloads", downloadRecordsCount);
                }
                case ACTOR -> {
                    domainMetrics.put("Project Applications", castingAppsTotal);
                    domainMetrics.put("Auditions Scheduled", auditionsTotal);
                    domainMetrics.put("Artist Contracts", artistContractsTotal);
                    domainMetrics.put("Uploaded Videos", profVideosCount);
                    monitorView = "casting-monitor";
                }
                case INFLUENCER -> {
                    domainMetrics.put("Brand Promo Requests", brandPromoReqCount);
                    domainMetrics.put("Movie Promo Requests", moviePromoReqCount);
                    domainMetrics.put("Uploaded Videos", profVideosCount);
                    monitorView = "brands-monitor";
                }
                case CASTING -> {
                    domainMetrics.put("Studios", castingCompaniesTotal);
                    domainMetrics.put("Projects", castingProjectsTotal);
                    domainMetrics.put("Applications", castingAppsTotal);
                    domainMetrics.put("Contracts", artistContractsTotal);
                    monitorView = "casting-monitor";
                }
                case BRAND -> {
                    domainMetrics.put("Campaigns", brandCampaignsTotal);
                    domainMetrics.put("Participants", campaignParticipantsTotal);
                    domainMetrics.put("Deliverables", campaignDeliverablesTotal);
                    domainMetrics.put("Promo Requests", brandPromoReqCount);
                    monitorView = "brands-monitor";
                }
                case EVENT_MANAGEMENT -> {
                    domainMetrics.put("Total Events", events.size());
                    domainMetrics.put("Active Events", activeEvents);
                    domainMetrics.put("Pass-Enabled Events", passPublishedEvents);
                    domainMetrics.put("Crew Bookings", profBookings.size());
                    monitorView = "events-monitor";
                }
                case VENDOR -> {
                    domainMetrics.put("Listed Venues", venuesTotal);
                    domainMetrics.put("Venue Bookings", venueBookings.size());
                    domainMetrics.put("Service Vendors", serviceVendorsTotal);
                    domainMetrics.put("Service Bookings", catBookings.size());
                    monitorView = "vendors-monitor";
                }
                case INVESTOR -> {
                    domainMetrics.put("Fundraising Requests", fundraisingReqCount);
                    domainMetrics.put("Approved Deals", approvedFundraisingCount);
                    domainMetrics.put("Investor Deals", investmentDealsCount);
                    monitorView = "fundraising-requests";
                }
                default -> {}
            }
            pm.put("metrics", domainMetrics);
            pm.put("monitorView", monitorView);
            portals.add(pm);
        }
        out.put("portalsCount", portals.size());
        out.put("portals", portals);
        return out;
    }

    public List<Map<String, Object>> listRazorpayTransactions() {
        return razorpayTransactionRepository.findTop100ByOrderByIdDesc().stream()
                .map(t -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", t.getId());
                    m.put("internalTxnRef", t.getInternalTxnRef());
                    m.put("razorpayOrderId", t.getRazorpayOrderId());
                    m.put("razorpayPaymentId", t.getRazorpayPaymentId());
                    m.put("moduleType", t.getModuleType());
                    m.put("payerRole", t.getPayerRole());
                    m.put("payerName", t.getPayerName());
                    m.put("payerEmail", t.getPayerEmail());
                    m.put("amountInr", t.getAmountInr());
                    m.put("currency", t.getCurrency());
                    m.put("status", t.getStatus());
                    m.put("failureReason", t.getFailureReason());
                    m.put("createdAt", t.getCreatedAt());
                    m.put("verifiedAt", t.getVerifiedAt());
                    return m;
                })
                .toList();
    }

    public List<Map<String, Object>> listUsers(String role, String verificationStatus, String accountStatus, String q) {
        String rF = notBlank(role) ? role.trim().toUpperCase() : null;
        String vF = notBlank(verificationStatus) ? verificationStatus.trim().toUpperCase() : null;
        String aF = notBlank(accountStatus) ? accountStatus.trim().toUpperCase() : null;
        String qF = notBlank(q) ? q.trim().toLowerCase() : null;

        return userAccountRepository.findAll().stream()
                .filter(u -> u.getRole() != null && u.getRole() != UserRole.ADMIN)
                .filter(u -> rF == null || u.getRole().name().equals(rF))
                .filter(u -> vF == null || (u.getVerificationStatus() != null ? u.getVerificationStatus().name() : "APPROVED").equals(vF))
                .filter(u -> aF == null || ("SUSPENDED".equals(aF) ? u.isSuspended() : !u.isSuspended()))
                .filter(u -> qF == null || contains(u.getFullName(), qF) || contains(u.getEmail(), qF) || contains(u.getPhone(), qF) || contains(u.getOrganizationName(), qF))
                .sorted(Comparator.comparing(UserAccount::getId).reversed())
                .map(this::toSafeUserMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> updateUserStatus(UserAccount admin, Long userId, String actionRaw, String reason) {
        UserAccount u = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        String action = actionRaw == null ? "" : actionRaw.trim().toUpperCase();
        String prevVer = u.getVerificationStatus() == null ? "APPROVED" : u.getVerificationStatus().name();
        String prevSusp = u.isSuspended() ? "SUSPENDED" : "ACTIVE";

        switch (action) {
            case "APPROVE" -> {
                u.setVerificationStatus(VerificationStatus.APPROVED);
                u.setVerifiedAt(LocalDateTime.now());
                u.setVerifiedBy(admin.getFullName());
                u.setRejectionReason(null);
                u.setSuspended(false);
                auditLogService.record(admin, "USER_APPROVED", "ADMIN_USERS", u.getId(), prevVer, "APPROVED",
                        "Admin approved " + u.getEmail() + (notBlank(reason) ? " (" + reason + ")" : ""));
                notifyUser(u, "Account Approved", "Your account has been approved by Admin.", "VERIFICATION_APPROVED", u.getId());
            }
            case "REJECT" -> {
                if (!notBlank(reason)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rejection reason is required.");
                u.setVerificationStatus(VerificationStatus.REJECTED);
                u.setVerifiedAt(LocalDateTime.now());
                u.setVerifiedBy(admin.getFullName());
                u.setRejectionReason(reason.trim());
                auditLogService.record(admin, "USER_REJECTED", "ADMIN_USERS", u.getId(), prevVer, "REJECTED",
                        "Rejected " + u.getEmail() + ": " + reason);
                notifyUser(u, "Verification Rejected", "Reason: " + reason, "VERIFICATION_REJECTED", u.getId());
            }
            case "RESUBMIT" -> {
                u.setVerificationStatus(VerificationStatus.PENDING);
                u.setVerifiedAt(null);
                u.setVerifiedBy(null);
                u.setRejectionReason(notBlank(reason) ? reason.trim() : null);
                auditLogService.record(admin, "RESUBMISSION_REQUESTED", "ADMIN_USERS", u.getId(), prevVer, "PENDING",
                        "Resubmission requested for " + u.getEmail() + (notBlank(reason) ? ": " + reason : ""));
                notifyUser(u, "Resubmission Required", notBlank(reason) ? reason : "Please resubmit verification documents.", "RESUBMISSION_REQUIRED", u.getId());
            }
            case "SUSPEND" -> {
                if (u.getRole() == UserRole.ADMIN) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot suspend an Admin account.");
                if (!notBlank(reason)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Suspension reason is required.");
                u.setSuspended(true);
                auditLogService.record(admin, "USER_SUSPENDED", "ADMIN_USERS", u.getId(), prevSusp, "SUSPENDED",
                        "Suspended " + u.getEmail() + ": " + reason);
                notifyUser(u, "Account Suspended", "Your account was suspended: " + reason, "ACCOUNT_SUSPENDED", u.getId());
            }
            case "REACTIVATE" -> {
                u.setSuspended(false);
                auditLogService.record(admin, "USER_REACTIVATED", "ADMIN_USERS", u.getId(), prevSusp, "ACTIVE",
                        "Reactivated " + u.getEmail());
                notifyUser(u, "Account Reactivated", "Your account has been reactivated by Admin.", "ACCOUNT_REACTIVATED", u.getId());
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported action: " + action);
        }
        UserAccount saved = userAccountRepository.save(u);
        if (saved.getRole() == UserRole.CASTING) {
            if ("APPROVE".equals(action) || "REJECT".equals(action) || "RESUBMIT".equals(action)) {
                portalBridgeService.syncCastingCompanyApproval(saved, saved.getVerificationStatus(), admin.getFullName());
            }
            if ("APPROVE".equals(action) || "SUSPEND".equals(action) || "REACTIVATE".equals(action)) {
                portalBridgeService.syncCastingCompanySuspension(saved, saved.isSuspended());
            }
        }
        portalBridgeService.syncInvestorVerification(saved);
        if (emailOtpService != null && ("APPROVE".equals(action) || "REJECT".equals(action))) {
            emailOtpService.sendApprovalDecisionEmail(saved, "APPROVE".equals(action), saved.getRejectionReason());
        }
        return toSafeUserMap(saved);
    }

    public List<Map<String, Object>> listEvents(String status, String eventType, String q) {
        String sF = notBlank(status) ? status.trim().toUpperCase() : null;
        String tF = notBlank(eventType) ? eventType.trim().toLowerCase() : null;
        String qF = notBlank(q) ? q.trim().toLowerCase() : null;

        return eventRepository.findAll().stream()
                .filter(e -> sF == null || (e.getStatus() != null && e.getStatus().equalsIgnoreCase(sF)))
                .filter(e -> tF == null || (e.getEventType() != null && e.getEventType().toLowerCase().contains(tF)))
                .filter(e -> qF == null || contains(e.getEventName(), qF) || contains(e.getCity(), qF) || contains(e.getOrganizer().getFullName(), qF))
                .sorted(Comparator.comparing(Event::getId).reversed())
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", e.getId());
                    m.put("eventName", e.getEventName());
                    m.put("eventType", e.getEventType());
                    m.put("city", e.getCity());
                    m.put("eventDate", e.getEventDate() == null ? "" : e.getEventDate().toString());
                    m.put("budget", e.getBudget());
                    m.put("expectedGuests", e.getExpectedGuests());
                    m.put("status", e.getStatus());
                    m.put("organizerName", e.getOrganizer().getFullName());
                    m.put("organizerEmail", e.getOrganizer().getEmail());
                    m.put("serviceVendorBookingsCount", catBookingRepository.findByEventIdOrderByIdDesc(e.getId()).size());
                    m.put("imageUrl", EventManagementService.resolveCoverUrl(e));
                    m.put("photos", EventManagementService.toPhotoUrls(e));
                    m.put("videos", EventManagementService.toVideoUrls(e));
                    return m;
                }).toList();
    }

    @Transactional
    public Map<String, Object> suspendEvent(UserAccount admin, Long eventId, String reason) {
        Event e = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        String prev = e.getStatus();
        e.setStatus("CANCELLED");
        e.setUpdatedAt(LocalDateTime.now());
        eventRepository.save(e);
        auditLogService.record(admin, "EVENT_SUSPENDED", "ADMIN_EVENTS", e.getId(), prev, "CANCELLED",
                "Admin suspended event " + e.getEventName() + (notBlank(reason) ? ": " + reason : ""));
        notifyUser(e.getOrganizer(), "Event Deactivated by Admin",
                "Event '" + e.getEventName() + "' was deactivated" + (notBlank(reason) ? ": " + reason : "."), "EVENT_SUSPENDED", e.getId());
        return Map.of("id", e.getId(), "status", e.getStatus());
    }

    public Map<String, Object> getCastingMonitoring() {
        List<CastingCompany> companies = castingCompanyRepository.findAll();
        List<CastingProject> projects = castingProjectRepository.findAll();
        List<ArtistContract> contracts = artistContractRepository.findAll();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("syncNote", "Read-only aggregation from in.sp.main Casting tables; full cross-module sync scheduled in Phase 4.");
        m.put("productionHousesCount", companies.size());
        m.put("projectsCount", projects.size());
        m.put("applicationsCount", castingApplicationRepository.count());
        m.put("auditionsCount", auditionScheduleRepository.count());
        m.put("contractsCount", contracts.size());
        m.put("expensesCount", productionExpenseRepository.count());
        m.put("productionHouses", companies.stream().map(c -> Map.of(
                "id", c.getId(), "companyName", nvl(c.getCompanyName()), "email", nvl(c.getCompanyEmail()),
                "status", nvl(c.getAccountStatus()), "verification", nvl(c.getDocumentVerification())
        )).toList());
        m.put("projects", projects.stream().map(p -> Map.of(
                "id", p.getId(), "title", nvl(p.getProjectTitle()), "type", nvl(p.getProjectType()),
                "city", nvl(p.getProjectLanguage()), "status", nvl(p.getStatus())
        )).toList());
        return m;
    }

    public Map<String, Object> getBrandsMonitoring() {
        List<Map<String, Object>> brands = listUsers("BRAND", null, null, null);
        List<Map<String, Object>> campaigns = brandCampaignRepository.findAll().stream().map(c -> {
            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("id", c.getId());
            cm.put("campaignCode", c.getCampaignCode());
            cm.put("title", c.getTitle());
            cm.put("brandEmail", c.getBrand() != null ? c.getBrand().getEmail() : "");
            cm.put("status", c.getStatus());
            cm.put("totalBudget", c.getTotalBudget());
            return cm;
        }).toList();
        long participantsCount = campaignParticipantRepository.count();
        long deliverablesCount = campaignDeliverableRepository.count();
        long contractsCount = platformContractRepository.findAll().stream()
                .filter(c -> "BRAND_CAMPAIGN".equalsIgnoreCase(c.getRelatedModule())).count();
        long paymentsCount = platformPaymentRepository.findAll().stream()
                .filter(p -> "BRAND_CAMPAIGN".equalsIgnoreCase(p.getRelatedModule())).count();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("brandsCount", brands.size());
        m.put("brands", brands);
        m.put("campaignsCount", campaigns.size());
        m.put("campaigns", campaigns);
        m.put("participantsCount", participantsCount);
        m.put("deliverablesCount", deliverablesCount);
        m.put("contractsCount", contractsCount);
        m.put("paymentsCount", paymentsCount);
        return m;
    }

    public Map<String, Object> getVendorsMonitoring() {
        List<Map<String, Object>> venues = venueRepository.findAll().stream().map(v -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", v.getId());
            m.put("venueName", v.getVenueName());
            m.put("venueType", v.getVenueType());
            m.put("city", v.getCity());
            m.put("pricePerDay", v.getPricePerDay());
            m.put("status", v.isActive() ? (v.isFlagged() ? "FLAGGED" : "ACTIVE") : "INACTIVE");
            m.put("vendorEmail", v.getVendor() != null ? v.getVendor().getEmail() : "");
            return m;
        }).toList();

        List<Map<String, Object>> serviceVendors = catVendorProfileRepository.findAll().stream().map(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("vendorId", p.getUserAccount().getId());
            m.put("businessName", p.getBusinessName());
            m.put("vendorCategory", p.getVendorCategory());
            m.put("city", p.getCity());
            m.put("email", p.getEmail());
            m.put("servicesCount", catServiceRepository.countByVendor(p.getUserAccount()));
            m.put("verified", p.getUserAccount().getVerificationStatus() == null ? "APPROVED" : p.getUserAccount().getVerificationStatus().name());
            return m;
        }).toList();

        return Map.of("venues", venues, "serviceVendors", serviceVendors);
    }

    public List<Map<String, Object>> listEnquiries() {
        List<Map<String, Object>> out = new ArrayList<>();
        venueEnquiryRepository.findAll().forEach(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", e.getEnquiryCode());
            m.put("module", "VENUE");
            m.put("sender", e.getCustomerName());
            m.put("receiver", e.getVenue() != null ? e.getVenue().getVenueName() : "");
            m.put("eventDate", e.getEventDate() == null ? "" : e.getEventDate().toString());
            m.put("status", nvl(e.getStatus()));
            out.add(m);
        });
        catBookingRepository.findAll().forEach(b -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", b.getBookingCode());
            m.put("module", "SERVICE_VENDOR");
            m.put("sender", b.getCustomerName());
            m.put("receiver", b.getVendor().getOrganizationName() != null ? b.getVendor().getOrganizationName() : b.getVendor().getFullName());
            m.put("eventDate", b.getEventDate() == null ? "" : b.getEventDate().toString());
            m.put("status", b.getStatus());
            out.add(m);
        });
        return out;
    }

    public List<Map<String, Object>> listQuotations() {
        List<Map<String, Object>> out = new ArrayList<>();
        venueQuotationRepository.findAll().forEach(q -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", q.getQuotationCode());
            m.put("module", "VENUE");
            m.put("customer", q.getCustomerName());
            m.put("provider", q.getVenue() != null ? q.getVenue().getVenueName() : "");
            m.put("amount", q.getTotalAmount());
            m.put("status", nvl(q.getStatus()));
            out.add(m);
        });
        catQuotationRepository.findAll().forEach(q -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", q.getQuotationCode());
            m.put("module", "SERVICE_VENDOR");
            m.put("customer", q.getCustomerName());
            m.put("provider", q.getVendor().getOrganizationName() != null ? q.getVendor().getOrganizationName() : q.getVendor().getFullName());
            m.put("amount", q.getGrandTotal());
            m.put("status", q.getStatus());
            out.add(m);
        });
        return out;
    }

    public List<Map<String, Object>> listBookings() {
        List<Map<String, Object>> out = new ArrayList<>();
        venueBookingRepository.findAll().forEach(b -> out.add(Map.of(
                "code", b.getBookingCode(), "module", "VENUE",
                "customer", nvl(b.getCustomerName()), "provider", b.getVenue() != null ? nvl(b.getVenue().getVenueName()) : "",
                "date", b.getEventDate() == null ? "" : b.getEventDate().toString(),
                "amount", b.getTotalAmount() == null ? BigDecimal.ZERO : b.getTotalAmount(),
                "status", nvl(b.getStatus())
        )));
        catBookingRepository.findAll().forEach(b -> out.add(Map.of(
                "code", b.getBookingCode(), "module", "SERVICE_VENDOR",
                "customer", nvl(b.getCustomerName()), "provider", nvl(b.getVendor().getOrganizationName()),
                "date", b.getEventDate() == null ? "" : b.getEventDate().toString(),
                "amount", b.getQuotedAmount() == null ? BigDecimal.ZERO : b.getQuotedAmount(),
                "status", nvl(b.getStatus())
        )));
        profBookingRepository.findAll().forEach(b -> out.add(Map.of(
                "code", b.getBookingCode(), "module", "EVENT_PROFESSIONAL",
                "customer", b.getOrganizer().getFullName(), "provider", b.getProfessional().getFullName(),
                "date", b.getEventDate() == null ? "" : b.getEventDate().toString(),
                "amount", b.getOfferedFee() == null ? BigDecimal.ZERO : b.getOfferedFee(),
                "status", nvl(b.getStatus())
        )));
        return out;
    }

    public List<Map<String, Object>> listNotifications(UserAccount admin) {
        return notificationRepository.findByRecipientOrderByCreatedAtDesc(admin).stream()
                .map(n -> Map.<String, Object>of(
                        "id", n.getId(), "title", n.getTitle(), "message", n.getMessage(),
                        "type", n.getType(), "read", n.isReadFlag(),
                        "createdAt", n.getCreatedAt() == null ? "" : n.getCreatedAt().toString()
                )).toList();
    }

    public Map<String, Object> getReports(String role) {
        Map<String, Object> ov = getOverview();
        Map<String, Object> rep = new LinkedHashMap<>(ov);
        if (notBlank(role)) {
            rep.put("filteredRoleUsers", listUsers(role, null, null, null).size());
        }
        return rep;
    }

    private Map<String, Object> toSafeUserMap(UserAccount u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("fullName", u.getFullName());
        m.put("email", u.getEmail());
        m.put("phone", u.getPhone());
        m.put("role", u.getRole().name());
        m.put("roleLabel", u.getRole().getDisplayName());
        m.put("organizationName", u.getOrganizationName());
        m.put("city", u.getCity());
        m.put("verificationStatus", u.getVerificationStatus() == null ? "APPROVED" : u.getVerificationStatus().name());
        m.put("suspended", u.isSuspended());
        m.put("accountStatus", u.isSuspended() ? "SUSPENDED" : "ACTIVE");
        m.put("documentType", u.getDocumentType());
        m.put("documentNumber", u.getDocumentNumber());
        return m;
    }

    private void notifyUser(UserAccount u, String title, String msg, String type, Long refId) {
        if (u != null) notificationRepository.save(new VendorNotification(u, title, msg, type, refId));
    }

    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }
    private static boolean contains(String val, String q) { return val != null && val.toLowerCase().contains(q); }
    private static String nvl(String s) { return s == null ? "" : s; }
}
