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
import java.util.stream.Collectors;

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
    @Autowired(required = false) private javax.sql.DataSource dataSource;
    @Autowired(required = false) private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
    @Autowired(required = false) private com.talentplatform.brand.repository.BrandProfileRepository brandProfileRepository;
    @Autowired(required = false) private OrganizerProfileRepository organizerProfileRepository;
    @Autowired(required = false) private VendorProfileRepository vendorProfileRepository;
    @Autowired(required = false) private VendorBookingAgreementRepository vendorBookingAgreementRepository;
    @Autowired(required = false) private com.talentplatform.brand.repository.BrandProfessionalContractRepository brandProfessionalContractRepository;
    @Autowired(required = false) private com.talentplatform.brand.repository.DirectContractRepository directContractRepository;
    @Autowired(required = false) private ProductionHouseRepository productionHouseRepository;
    @Autowired(required = false) private ProductionProjectRepository productionProjectRepository;
    @Autowired(required = false) private FaceRequestRepository faceRequestRepository;
    @Autowired(required = false) private ArtistProfileRepository artistProfileRepository;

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
        long productionHouses = users.stream().filter(u -> u.getRole() == UserRole.PRODUCTION_HOUSE).count();
        long suspended = users.stream().filter(UserAccount::isSuspended).count();
        long active = totalUsers - suspended;
        long pendingVer = users.stream()
                .filter(u -> u.getRole() != UserRole.ACTOR && u.getRole() != UserRole.INFLUENCER && u.getRole() != UserRole.USER)
                .filter(u -> u.getVerificationStatus() == VerificationStatus.PENDING)
                .count();
        long approvedVer = users.stream()
                .filter(u -> u.getRole() == UserRole.ACTOR || u.getRole() == UserRole.INFLUENCER || u.getRole() == UserRole.USER
                        || u.getVerificationStatus() == null || u.getVerificationStatus() == VerificationStatus.APPROVED)
                .count();
        long rejectedVer = users.stream()
                .filter(u -> u.getRole() != UserRole.ACTOR && u.getRole() != UserRole.INFLUENCER && u.getRole() != UserRole.USER)
                .filter(u -> u.getVerificationStatus() == VerificationStatus.REJECTED)
                .count();

        long activeEvents = events.stream().filter(e -> "PUBLISHED".equalsIgnoreCase(e.getStatus()) || "IN_PROGRESS".equalsIgnoreCase(e.getStatus()) || "ONGOING".equalsIgnoreCase(e.getStatus())).count();
        long completedEvents = events.stream().filter(e -> "COMPLETED".equalsIgnoreCase(e.getStatus())).count();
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
        out.put("productionHousesCount", productionHouses);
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
        long productionHouseProfilesTotal = productionHouseRepository != null ? productionHouseRepository.count() : productionHouses;
        long productionProjectsTotal = productionProjectRepository != null ? productionProjectRepository.count() : 0L;
        long faceRequestsTotal = faceRequestRepository != null ? faceRequestRepository.count() : 0L;

        out.put("totalEvents", events.size());
        out.put("activeEvents", activeEvents);
        out.put("completedEvents", completedEvents);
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
                UserRole.PRODUCTION_HOUSE,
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
            boolean noAdminVerification = role == UserRole.USER || role == UserRole.ACTOR || role == UserRole.INFLUENCER;
            long rPend = noAdminVerification ? 0 : roleUsers.stream().filter(u -> u.getVerificationStatus() == VerificationStatus.PENDING).count();
            long rRej = noAdminVerification ? 0 : roleUsers.stream().filter(u -> u.getVerificationStatus() == VerificationStatus.REJECTED).count();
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
            pm.put("portalName", role == UserRole.PRODUCTION_HOUSE ? "Production Houses" : role.getDisplayName());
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
                case PRODUCTION_HOUSE -> {
                    domainMetrics.put("Registered Houses", productionHouseProfilesTotal);
                    domainMetrics.put("Movie Projects", productionProjectsTotal);
                    domainMetrics.put("Face Requests", faceRequestsTotal);
                    domainMetrics.put("Fundraising Requests", fundraisingReqCount);
                    monitorView = "production-houses";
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
                    domainMetrics.put("Investor Deals", investmentDealsCount);
                    monitorView = "fundraising-compliance";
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
                    m.put("referenceId", t.getReferenceId());
                    m.put("payerUserId", t.getPayerUserId());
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
        final Set<String> roleFilterSet;
        if (rF == null) {
            roleFilterSet = null;
        } else if ("PRO_USER".equals(rF)) {
            roleFilterSet = Set.of("ACTOR", "USER");
        } else {
            roleFilterSet = Arrays.stream(rF.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toSet());
        }
        String vF = notBlank(verificationStatus) ? verificationStatus.trim().toUpperCase() : null;
        String aF = notBlank(accountStatus) ? accountStatus.trim().toUpperCase() : null;
        String qF = notBlank(q) ? q.trim().toLowerCase() : null;

        return userAccountRepository.findAll().stream()
                .filter(u -> u.getRole() != null && u.getRole() != UserRole.ADMIN)
                .filter(u -> roleFilterSet == null || roleFilterSet.contains(u.getRole().name()))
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
                String finalReason = notBlank(reason) ? reason.trim() : "Blocked by Admin";
                u.setSuspended(true);
                auditLogService.record(admin, "USER_SUSPENDED", "ADMIN_USERS", u.getId(), prevSusp, "SUSPENDED",
                        "Blocked " + u.getEmail() + ": " + finalReason);
                notifyUser(u, "Account Blocked", "Your account was blocked: " + finalReason, "ACCOUNT_SUSPENDED", u.getId());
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
        if (saved.getRole() == UserRole.PRODUCTION_HOUSE && productionHouseRepository != null) {
            productionHouseRepository.findByUserAccount(saved).ifPresent(ph -> {
                if ("APPROVE".equals(action)) {
                    ph.setVerificationStatus("APPROVED");
                    ph.setVerifiedBadge(true);
                    ph.setRejectionReason(null);
                    ph.setSuspended(false);
                } else if ("REJECT".equals(action)) {
                    ph.setVerificationStatus("REJECTED");
                    ph.setVerifiedBadge(false);
                    ph.setRejectionReason(saved.getRejectionReason());
                } else if ("RESUBMIT".equals(action)) {
                    ph.setVerificationStatus("PENDING");
                    ph.setVerifiedBadge(false);
                } else if ("SUSPEND".equals(action)) {
                    ph.setSuspended(true);
                } else if ("REACTIVATE".equals(action)) {
                    ph.setSuspended(false);
                }
                productionHouseRepository.save(ph);
            });
        }
        portalBridgeService.syncInvestorVerification(saved);
        if (emailOtpService != null && ("APPROVE".equals(action) || "REJECT".equals(action))) {
            emailOtpService.sendApprovalDecisionEmail(saved, "APPROVE".equals(action), saved.getRejectionReason());
        }
        return toSafeUserMap(saved);
    }

    @Transactional
    public Map<String, Object> deleteUserAccount(UserAccount admin, Long userId) {
        UserAccount u = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (u.getRole() == UserRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot delete an Admin account.");
        }
        String email = u.getEmail();
        String role = u.getRole() != null ? u.getRole().name() : "USER";

        if (u.getRole() == UserRole.CASTING) {
            try {
                castingCompanyRepository.findByCompanyEmailIgnoreCase(email).ifPresent(castingCompanyRepository::delete);
            } catch (Exception ignored) {}
        }
        if (u.getRole() == UserRole.BRAND && brandProfileRepository != null) {
            try {
                brandProfileRepository.findByAccountEmailIgnoreCase(email).ifPresent(brandProfileRepository::delete);
            } catch (Exception ignored) {}
        }

        cleanupForeignKeyReferences("user_accounts", userId);
        userAccountRepository.deleteById(userId);
        auditLogService.record(admin, "USER_DELETED", "ADMIN_USERS", userId, role, "DELETED",
                "Deleted account and details for " + email + " (" + role + ")");
        return Map.of("deleted", true, "id", userId, "email", email, "role", role);
    }

    private void cleanupForeignKeyReferences(String targetTable, Long targetId) {
        if (dataSource == null || jdbcTemplate == null || targetId == null) return;
        List<String[]> refs = new ArrayList<>();
        try (java.sql.Connection conn = dataSource.getConnection()) {
            java.sql.DatabaseMetaData meta = conn.getMetaData();
            String catalog = conn.getCatalog();
            String schema = conn.getSchema();
            for (String tbl : List.of(targetTable.toLowerCase(Locale.ROOT), targetTable.toUpperCase(Locale.ROOT))) {
                try (java.sql.ResultSet rs = meta.getExportedKeys(catalog, schema, tbl)) {
                    while (rs.next()) {
                        String fkTable = rs.getString("FKTABLE_NAME");
                        String fkCol = rs.getString("FKCOLUMN_NAME");
                        if (fkTable != null && fkCol != null && !fkTable.equalsIgnoreCase(targetTable)) {
                            refs.add(new String[]{fkTable, fkCol});
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        for (int pass = 0; pass < 3; pass++) {
            for (String[] ref : refs) {
                String fkTable = ref[0];
                String fkCol = ref[1];
                if (!fkTable.matches("[A-Za-z0-9_]+") || !fkCol.matches("[A-Za-z0-9_]+")) continue;
                try {
                    if ("audit_logs".equalsIgnoreCase(fkTable)) {
                        jdbcTemplate.update("UPDATE " + fkTable + " SET " + fkCol + " = NULL WHERE " + fkCol + " = ?", targetId);
                    } else {
                        jdbcTemplate.update("DELETE FROM " + fkTable + " WHERE " + fkCol + " = ?", targetId);
                    }
                } catch (Exception ignored) {}
            }
        }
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
                    m.put("organizerName", e.getOrganizer() != null ? e.getOrganizer().getFullName() : "Organizer");
                    m.put("organizerEmail", e.getOrganizer() != null ? e.getOrganizer().getEmail() : "");
                    String orgLogo = resolveAccountMediaUrl(e.getOrganizer());
                    m.put("organizerLogoUrl", orgLogo);
                    m.put("serviceVendorBookingsCount", catBookingRepository.findByEventIdOrderByIdDesc(e.getId()).size());
                    m.put("imageUrl", EventManagementService.resolveCoverUrl(e));
                    m.put("photos", EventManagementService.toPhotoUrls(e));
                    m.put("videos", EventManagementService.toVideoUrls(e));
                    return m;
                }).toList();
    }

    @Transactional
    public Map<String, Object> suspendEvent(UserAccount admin, Long eventId, String reason) {
        return moderateEvent(admin, eventId, "SUSPEND", reason);
    }

    @Transactional
    public Map<String, Object> moderateEvent(UserAccount admin, Long eventId, String actionRaw, String reason) {
        Event e = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        String prev = nvl(e.getStatus());
        String action = actionRaw == null ? "SUSPEND" : actionRaw.trim().toUpperCase(Locale.ROOT);
        String nextStatus = switch (action) {
            case "SUSPEND" -> "SUSPENDED";
            case "BLOCK" -> "BLOCKED";
            case "REACTIVATE", "UNBLOCK", "ACTIVATE" -> "PUBLISHED";
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported action: " + action);
        };
        e.setStatus(nextStatus);
        if ("SUSPENDED".equals(nextStatus) || "BLOCKED".equals(nextStatus)) {
            e.setPassesPublished(false);
        }
        e.setUpdatedAt(LocalDateTime.now());
        eventRepository.save(e);
        String finalReason = notBlank(reason) ? reason.trim() : ("Security moderation: " + nextStatus);
        auditLogService.record(admin, "EVENT_" + nextStatus, "ADMIN_EVENTS", e.getId(), prev, nextStatus,
                "Event #" + e.getId() + " (" + e.getEventName() + ") -> " + nextStatus + ": " + finalReason);
        notifyUser(e.getOrganizer(), "Event " + nextStatus + " by Admin",
                "Event '" + e.getEventName() + "' was marked " + nextStatus + ": " + finalReason, "EVENT_" + nextStatus, e.getId());
        return Map.of("id", e.getId(), "eventName", nvl(e.getEventName()), "status", e.getStatus());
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
        Map<Long, CastingCompany> companyById = new HashMap<>();
        Map<Long, String> companyLogoById = new HashMap<>();
        for (CastingCompany c : companies) {
            companyById.put(c.getId(), c);
            String logo = normalizeMediaUrl(c.getCompanyLogoPath());
            if (!notBlank(logo) && notBlank(c.getCompanyEmail())) {
                logo = userAccountRepository.findByEmailIgnoreCase(c.getCompanyEmail().trim())
                        .map(u -> normalizeMediaUrl(PortalBridgeService.buildPhotoUrl(u.getProfilePhotoFileName())))
                        .orElse("");
            }
            companyLogoById.put(c.getId(), logo);
        }

        m.put("productionHouses", companies.stream().map(c -> Map.of(
                "id", c.getId(), "companyName", nvl(c.getCompanyName()), "email", nvl(c.getCompanyEmail()),
                "status", nvl(c.getAccountStatus()), "verification", nvl(c.getDocumentVerification()),
                "logoUrl", companyLogoById.getOrDefault(c.getId(), "")
        )).toList());
        m.put("projects", projects.stream().map(p -> {
            CastingCompany cc = p.getCompanyId() != null ? companyById.get(p.getCompanyId()) : null;
            String cLogo = p.getCompanyId() != null ? companyLogoById.getOrDefault(p.getCompanyId(), "") : "";
            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("id", p.getId());
            pm.put("title", nvl(p.getProjectTitle()));
            pm.put("type", nvl(p.getProjectType()));
            pm.put("city", nvl(p.getProjectLanguage()));
            pm.put("status", nvl(p.getStatus()));
            pm.put("companyName", cc != null ? nvl(cc.getCompanyName()) : "");
            pm.put("companyLogoUrl", cLogo);
            pm.put("posterUrl", normalizeMediaUrl(p.getProjectPosterPath()));
            return pm;
        }).toList());
        return m;
    }

    @Transactional
    public Map<String, Object> updateCastingProjectModeration(UserAccount admin, Long projectId, String actionRaw, String reason) {
        CastingProject p = castingProjectRepository.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting project not found."));
        String action = actionRaw == null ? "" : actionRaw.trim().toUpperCase(Locale.ROOT);
        String prevStatus = nvl(p.getStatus());
        String nextStatus = switch (action) {
            case "SUSPEND" -> "SUSPENDED";
            case "BLOCK" -> "BLOCKED";
            case "REACTIVATE", "UNBLOCK", "ACTIVATE" -> "ACTIVE";
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported action: " + action);
        };
        p.setStatus(nextStatus);
        if ("SUSPENDED".equals(nextStatus) || "BLOCKED".equals(nextStatus)) {
            p.setOpenForInvestment(false);
        }
        CastingProject saved = castingProjectRepository.save(p);
        String finalReason = notBlank(reason) ? reason.trim() : ("Security moderation: " + nextStatus);
        auditLogService.record(admin, "CASTING_PROJECT_" + nextStatus, "ADMIN_CASTING", saved.getId(), prevStatus, nextStatus,
                "Project #" + saved.getId() + " (" + nvl(saved.getProjectTitle()) + ") -> " + nextStatus + ": " + finalReason);
        if (saved.getCompanyId() != null) {
            castingCompanyRepository.findById(saved.getCompanyId())
                    .filter(c -> notBlank(c.getCompanyEmail()))
                    .flatMap(c -> userAccountRepository.findByEmailIgnoreCase(c.getCompanyEmail()))
                    .ifPresent(u -> notifyUser(u, "Movie Project " + nextStatus,
                            "Your casting project '" + nvl(saved.getProjectTitle()) + "' was marked " + nextStatus + " by Admin: " + finalReason,
                            "CASTING_PROJECT_" + nextStatus, saved.getId()));
        }
        return Map.of("id", saved.getId(), "title", nvl(saved.getProjectTitle()), "status", nextStatus);
    }

    @Transactional
    public Map<String, Object> updateBrandCampaignModeration(UserAccount admin, Long campaignId, String actionRaw, String reason) {
        BrandCampaign c = brandCampaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand promotion campaign not found."));
        String action = actionRaw == null ? "" : actionRaw.trim().toUpperCase(Locale.ROOT);
        String prevStatus = nvl(c.getStatus());
        String nextStatus = switch (action) {
            case "SUSPEND" -> "SUSPENDED";
            case "BLOCK" -> "BLOCKED";
            case "REACTIVATE", "UNBLOCK", "ACTIVATE" -> "PUBLISHED";
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported action: " + action);
        };
        c.setStatus(nextStatus);
        BrandCampaign saved = brandCampaignRepository.save(c);
        String finalReason = notBlank(reason) ? reason.trim() : ("Security moderation: " + nextStatus);
        auditLogService.record(admin, "BRAND_CAMPAIGN_" + nextStatus, "ADMIN_BRANDS", saved.getId(), prevStatus, nextStatus,
                "Campaign #" + saved.getId() + " (" + nvl(saved.getTitle()) + ") -> " + nextStatus + ": " + finalReason);
        if (saved.getBrand() != null) {
            notifyUser(saved.getBrand(), "Brand Promotion " + nextStatus,
                    "Your brand campaign '" + nvl(saved.getTitle()) + "' was marked " + nextStatus + " by Admin: " + finalReason,
                    "BRAND_CAMPAIGN_" + nextStatus, saved.getId());
        }
        return Map.of("id", saved.getId(), "title", nvl(saved.getTitle()), "status", nextStatus);
    }

    public Map<String, Object> getBrandsMonitoring() {
        Map<String, String> brandLogoByEmail = new HashMap<>();
        if (brandProfileRepository != null) {
            brandProfileRepository.findAll().forEach(bp -> {
                if (notBlank(bp.getAccountEmail()) && notBlank(bp.getLogoUrl())) {
                    brandLogoByEmail.putIfAbsent(bp.getAccountEmail().trim().toLowerCase(Locale.ROOT), normalizeMediaUrl(bp.getLogoUrl()));
                }
            });
        }
        List<Map<String, Object>> brands = listUsers("BRAND", null, null, null).stream()
                .map(bm -> {
                    Map<String, Object> copy = new LinkedHashMap<>(bm);
                    String em = String.valueOf(bm.getOrDefault("email", "")).trim().toLowerCase(Locale.ROOT);
                    String logo = brandLogoByEmail.getOrDefault(em, "");
                    if (!notBlank(logo)) logo = String.valueOf(bm.getOrDefault("logoUrl", ""));
                    if (!notBlank(logo)) logo = String.valueOf(bm.getOrDefault("profilePhotoUrl", ""));
                    copy.put("logoUrl", logo);
                    return copy;
                })
                .toList();
        List<Map<String, Object>> campaigns = brandCampaignRepository.findAll().stream().map(c -> {
            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("id", c.getId());
            cm.put("campaignCode", c.getCampaignCode());
            cm.put("title", c.getTitle());
            String bEmail = c.getBrand() != null ? c.getBrand().getEmail() : "";
            String bLogo = brandLogoByEmail.getOrDefault(nvl(bEmail).trim().toLowerCase(Locale.ROOT), "");
            if (!notBlank(bLogo)) bLogo = resolveAccountMediaUrl(c.getBrand());
            cm.put("brandEmail", bEmail);
            cm.put("brandLogoUrl", bLogo);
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
            m.put("status", !v.isActive() ? (v.isFlagged() ? "BLOCKED" : "SUSPENDED") : (v.isFlagged() ? "FLAGGED" : "ACTIVE"));
            m.put("vendorEmail", v.getVendor() != null ? v.getVendor().getEmail() : "");
            String vLogo = resolveAccountMediaUrl(v.getVendor());
            if (!notBlank(vLogo) && notBlank(v.getCoverImageFileName())) {
                vLogo = "/api/venues/media/" + v.getCoverImageFileName().trim();
            }
            m.put("logoUrl", vLogo);
            return m;
        }).toList();

        List<Map<String, Object>> serviceVendors = catVendorProfileRepository.findAll().stream()
                .filter(p -> p.getUserAccount() != null)
                .map(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("vendorId", p.getUserAccount().getId());
            m.put("businessName", p.getBusinessName());
            m.put("vendorCategory", p.getVendorCategory());
            m.put("city", p.getCity());
            m.put("email", p.getEmail());
            m.put("servicesCount", catServiceRepository.countByVendor(p.getUserAccount()));
            m.put("verified", p.getUserAccount().getVerificationStatus() == null ? "APPROVED" : p.getUserAccount().getVerificationStatus().name());
            m.put("suspended", p.getUserAccount().isSuspended());
            m.put("accountStatus", p.getUserAccount().isSuspended() ? "SUSPENDED" : "ACTIVE");
            String svLogo = notBlank(p.getLogoFileName()) ? "/api/category-vendors/logo/" + p.getLogoFileName().trim() : "";
            if (!notBlank(svLogo)) svLogo = resolveAccountMediaUrl(p.getUserAccount());
            m.put("logoUrl", svLogo);
            return m;
        }).toList();

        return Map.of("venues", venues, "serviceVendors", serviceVendors);
    }

    @Transactional
    public Map<String, Object> updateVenueModeration(UserAccount admin, Long venueId, String actionRaw, String reason) {
        Venue v = venueRepository.findById(venueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue not found."));
        String action = actionRaw == null ? "" : actionRaw.trim().toUpperCase(Locale.ROOT);
        String prevStatus = !v.isActive() ? (v.isFlagged() ? "BLOCKED" : "SUSPENDED") : (v.isFlagged() ? "FLAGGED" : "ACTIVE");
        String nextStatus;
        switch (action) {
            case "SUSPEND" -> {
                v.setActive(false);
                v.setFlagged(false);
                nextStatus = "SUSPENDED";
            }
            case "BLOCK" -> {
                v.setActive(false);
                v.setFlagged(true);
                nextStatus = "BLOCKED";
            }
            case "REACTIVATE", "UNBLOCK", "ACTIVATE" -> {
                v.setActive(true);
                v.setFlagged(false);
                nextStatus = "ACTIVE";
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported action: " + action);
        }
        Venue saved = venueRepository.save(v);
        String finalReason = notBlank(reason) ? reason.trim() : ("Security moderation: " + nextStatus);
        auditLogService.record(admin, "VENUE_" + nextStatus, "ADMIN_VENDORS", saved.getId(), prevStatus, nextStatus,
                "Venue #" + saved.getId() + " (" + nvl(saved.getVenueName()) + ") -> " + nextStatus + ": " + finalReason);
        if (saved.getVendor() != null) {
            notifyUser(saved.getVendor(), "Venue Listing " + nextStatus,
                    "Your venue listing '" + nvl(saved.getVenueName()) + "' was marked " + nextStatus + " by Admin: " + finalReason,
                    "VENUE_" + nextStatus, saved.getId());
        }
        return Map.of("id", saved.getId(), "venueName", nvl(saved.getVenueName()), "status", nextStatus);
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
                .map(n -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", n.getId());
                    m.put("title", n.getTitle());
                    m.put("message", n.getMessage());
                    m.put("type", n.getType());
                    m.put("referenceId", n.getReferenceId());
                    m.put("read", n.isReadFlag());
                    m.put("createdAt", n.getCreatedAt() == null ? "" : n.getCreatedAt().toString());
                    return m;
                }).toList();
    }

    @Transactional
    public void markNotificationRead(UserAccount admin, Long notificationId) {
        VendorNotification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found."));
        if (notification.getRecipient() == null || !notification.getRecipient().getId().equals(admin.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        notification.setReadFlag(true);
        notificationRepository.save(notification);
    }

    @Transactional
    public int markAllNotificationsRead(UserAccount admin) {
        List<VendorNotification> list = notificationRepository.findByRecipientOrderByCreatedAtDesc(admin);
        int count = 0;
        for (VendorNotification n : list) {
            if (!n.isReadFlag()) {
                n.setReadFlag(true);
                count++;
            }
        }
        if (count > 0) {
            notificationRepository.saveAll(list);
        }
        return count;
    }

    @Transactional
    public int deleteAllNotifications(UserAccount admin) {
        List<VendorNotification> list = notificationRepository.findByRecipientOrderByCreatedAtDesc(admin);
        int count = list.size();
        if (count > 0) {
            notificationRepository.deleteAll(list);
        }
        return count;
    }

    public Map<String, Object> getReports(String role) {
        Map<String, Object> ov = getOverview();
        Map<String, Object> rep = new LinkedHashMap<>(ov);
        if (notBlank(role)) {
            rep.put("filteredRoleUsers", listUsers(role, null, null, null).size());
        }
        return rep;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listAllContractsAndAgreements(List<Map<String, Object>> platformContracts) {
        List<Map<String, Object>> out = new ArrayList<>();
        Set<String> seenNumbers = new HashSet<>();

        // 1. PlatformContract records
        if (platformContracts != null) {
            for (Map<String, Object> raw : platformContracts) {
                Map<String, Object> m = new LinkedHashMap<>(raw);
                String num = String.valueOf(m.getOrDefault("contractNumber", ""));
                if (!num.isBlank()) seenNumbers.add(num);
                boolean firstSigned = Boolean.TRUE.equals(m.get("acceptedByFirstParty"));
                boolean secondSigned = Boolean.TRUE.equals(m.get("acceptedBySecondParty"));
                String st = String.valueOf(m.getOrDefault("contractStatus", "")).toUpperCase(Locale.ROOT);
                if (!firstSigned && ("SENT".equals(st) || "ACCEPTED".equals(st) || "ACTIVE".equals(st) || "COMPLETED".equals(st))) {
                    firstSigned = true;
                }
                if (!secondSigned && ("ACCEPTED".equals(st) || "ACTIVE".equals(st) || "COMPLETED".equals(st))) {
                    secondSigned = true;
                }
                m.put("uid", "PLATFORM-" + m.get("id"));
                m.put("source", "PLATFORM_CONTRACT");
                m.put("title", nvl(String.valueOf(m.getOrDefault("serviceDetails", "Platform Agreement"))));
                m.put("acceptedByFirstParty", firstSigned);
                m.put("acceptedBySecondParty", secondSigned);
                m.put("firstPartySignedAt", firstSigned ? nvl(String.valueOf(m.getOrDefault("createdAt", ""))) : "");
                m.put("secondPartySignedAt", secondSigned ? nvl(String.valueOf(m.getOrDefault("acceptedAt", m.getOrDefault("updatedAt", "")))) : "");
                m.put("firstPartySignatureName", firstSigned ? nvl(String.valueOf(m.getOrDefault("firstPartyName", ""))) : "");
                m.put("secondPartySignatureName", secondSigned ? nvl(String.valueOf(m.getOrDefault("secondPartyName", ""))) : "");
                if (!notBlank(String.valueOf(m.getOrDefault("firstPartyEmail", ""))) && m.get("firstPartyId") instanceof Number n1) {
                    userAccountRepository.findById(n1.longValue()).ifPresent(u -> {
                        m.put("firstPartyEmail", nvl(u.getEmail()));
                        if (!notBlank(String.valueOf(m.getOrDefault("firstPartyRole", ""))) && u.getRole() != null) m.put("firstPartyRole", u.getRole().getDisplayName());
                    });
                }
                if (!notBlank(String.valueOf(m.getOrDefault("secondPartyEmail", ""))) && m.get("secondPartyId") instanceof Number n2) {
                    userAccountRepository.findById(n2.longValue()).ifPresent(u -> {
                        m.put("secondPartyEmail", nvl(u.getEmail()));
                        if (!notBlank(String.valueOf(m.getOrDefault("secondPartyRole", ""))) && u.getRole() != null) m.put("secondPartyRole", u.getRole().getDisplayName());
                    });
                }
                out.add(m);
            }
        }

        // 2. BrandProfessionalContract records (both parties' digital signatures & full terms)
        if (brandProfessionalContractRepository != null) {
            brandProfessionalContractRepository.findAll().forEach(bc -> {
                String code = notBlank(bc.getContractCode()) ? bc.getContractCode() : ("BPC-" + bc.getId());
                if (!seenNumbers.add(code)) return;
                boolean brandSigned = notBlank(bc.getBrandSignatureData()) || notBlank(bc.getBrandSignatureName()) || bc.getBrandCountersignedAt() != null;
                boolean profSigned = notBlank(bc.getProfessionalSignatureData()) || bc.getProfessionalSignedAt() != null;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("uid", "BRAND-" + bc.getId());
                m.put("id", bc.getId());
                m.put("source", "BRAND_CONTRACT");
                m.put("contractNumber", code);
                m.put("contractType", notBlank(bc.getContractType()) ? bc.getContractType() : "BRAND_PROFESSIONAL");
                m.put("relatedModule", "BRAND_PROMOTIONS");
                m.put("relatedRecordId", bc.getId());
                m.put("title", notBlank(bc.getTitle()) ? bc.getTitle() : "Brand Collaboration Agreement");
                m.put("firstPartyId", bc.getBrandId());
                m.put("firstPartyName", nvl(bc.getBrandName()));
                m.put("firstPartyRole", "BRAND");
                String bcBrandEmail = "";
                if (brandProfileRepository != null && bc.getBrandId() != null) {
                    bcBrandEmail = brandProfileRepository.findById(bc.getBrandId()).map(bp -> nvl(bp.getAccountEmail())).orElse("");
                }
                if (!notBlank(bcBrandEmail) && bc.getBrandId() != null) {
                    bcBrandEmail = userAccountRepository.findById(bc.getBrandId()).map(u -> nvl(u.getEmail())).orElse("");
                }
                m.put("firstPartyEmail", bcBrandEmail);
                m.put("secondPartyId", bc.getProfessionalUserId());
                m.put("secondPartyName", notBlank(bc.getProfessionalName()) ? bc.getProfessionalName() : nvl(bc.getRecipientName()));
                m.put("secondPartyRole", notBlank(bc.getPartyType()) ? bc.getPartyType() : "PROFESSIONAL");
                String bcProfEmail = nvl(bc.getProfessionalEmail());
                if (!notBlank(bcProfEmail) && bc.getProfessionalUserId() != null) {
                    bcProfEmail = userAccountRepository.findById(bc.getProfessionalUserId()).map(u -> nvl(u.getEmail())).orElse("");
                }
                m.put("secondPartyEmail", bcProfEmail);
                m.put("serviceDetails", notBlank(bc.getScopeOfWork()) ? bc.getScopeOfWork() : nvl(bc.getDeliverables()));
                m.put("deliverables", nvl(bc.getDeliverables()));
                m.put("termsAndConditions", nvl(bc.getLegalTerms()));
                m.put("terminationTerms", nvl(bc.getTerminationTerms()));
                m.put("paymentTerms", nvl(bc.getPaymentMilestones()));
                m.put("agreedAmount", bc.getPaymentAmount() != null ? bc.getPaymentAmount() : BigDecimal.ZERO);
                m.put("startDate", bc.getStartDate() != null ? bc.getStartDate().toString() : "");
                m.put("endDate", bc.getEndDate() != null ? bc.getEndDate().toString() : "");
                m.put("contractStatus", nvl(bc.getStatus()));
                m.put("acceptedByFirstParty", brandSigned);
                m.put("acceptedBySecondParty", profSigned);
                m.put("firstPartySignedAt", bc.getBrandCountersignedAt() != null ? bc.getBrandCountersignedAt().toString() : "");
                m.put("secondPartySignedAt", bc.getProfessionalSignedAt() != null ? bc.getProfessionalSignedAt().toString() : "");
                m.put("firstPartySignatureName", notBlank(bc.getBrandSignatureName()) ? bc.getBrandSignatureName() : (brandSigned ? nvl(bc.getBrandName()) : ""));
                m.put("secondPartySignatureName", profSigned ? nvl(bc.getProfessionalName()) : "");
                m.put("firstPartySignatureData", nvl(bc.getBrandSignatureData()));
                m.put("secondPartySignatureData", nvl(bc.getProfessionalSignatureData()));
                m.put("acceptedAt", bc.getBrandCountersignedAt() != null ? bc.getBrandCountersignedAt().toString()
                        : (bc.getProfessionalSignedAt() != null ? bc.getProfessionalSignedAt().toString() : ""));
                m.put("createdAt", bc.getCreatedAt() != null ? bc.getCreatedAt().toString() : "");
                out.add(m);
            });
        }

        // 3. VendorBookingAgreement records
        if (vendorBookingAgreementRepository != null) {
            vendorBookingAgreementRepository.findAll().forEach(va -> {
                String code = notBlank(va.getAgreementCode()) ? va.getAgreementCode() : ("VBA-" + va.getId());
                if (!seenNumbers.add(code)) return;
                String relMod = "CATEGORY_BOOKING".equalsIgnoreCase(va.getBookingSource()) ? "CATEGORY_VENDOR_BOOKING" : "VENUE_BOOKING";
                UserAccount vendor = va.getVendor();
                UserAccount client = va.getClient();
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("uid", "VENDOR-" + va.getId());
                m.put("id", va.getId());
                m.put("source", "VENDOR_AGREEMENT");
                m.put("contractNumber", code);
                m.put("contractType", nvl(va.getBookingSource()));
                m.put("relatedModule", relMod);
                m.put("relatedRecordId", va.getBookingId());
                m.put("bookingCode", nvl(va.getBookingCode()));
                m.put("title", notBlank(va.getTitle()) ? va.getTitle() : "Vendor Booking Agreement");
                m.put("firstPartyId", vendor != null ? vendor.getId() : null);
                m.put("firstPartyName", vendor != null ? nvl(vendor.getFullName()) : "Vendor");
                m.put("firstPartyRole", "VENDOR");
                m.put("firstPartyEmail", vendor != null ? nvl(vendor.getEmail()) : "");
                m.put("secondPartyId", client != null ? client.getId() : null);
                m.put("secondPartyName", client != null ? nvl(client.getFullName()) : "Client");
                m.put("secondPartyRole", client != null && client.getRole() != null ? client.getRole().name() : "CLIENT");
                m.put("secondPartyEmail", client != null ? nvl(client.getEmail()) : "");
                m.put("serviceDetails", notBlank(va.getTitle()) ? (va.getTitle() + " (" + nvl(va.getBookingCode()) + ")") : nvl(va.getBookingCode()));
                m.put("termsAndConditions", nvl(va.getTermsText()));
                m.put("terminationTerms", nvl(va.getCancellationPolicy()));
                m.put("agreedAmount", BigDecimal.ZERO);
                m.put("contractStatus", nvl(va.getStatus()));
                m.put("acceptedByFirstParty", va.isVendorSigned());
                m.put("acceptedBySecondParty", va.isClientSigned());
                m.put("firstPartySignedAt", va.getVendorSignedAt() != null ? va.getVendorSignedAt().toString() : "");
                m.put("secondPartySignedAt", va.getClientSignedAt() != null ? va.getClientSignedAt().toString() : "");
                m.put("firstPartySignatureName", va.isVendorSigned() && vendor != null ? nvl(vendor.getFullName()) : "");
                m.put("secondPartySignatureName", va.isClientSigned() && client != null ? nvl(client.getFullName()) : "");
                m.put("acceptedAt", va.isVendorSigned() && va.isClientSigned()
                        ? (va.getClientSignedAt() != null ? va.getClientSignedAt().toString() : (va.getVendorSignedAt() != null ? va.getVendorSignedAt().toString() : ""))
                        : "");
                m.put("createdAt", va.getCreatedAt() != null ? va.getCreatedAt().toString() : "");
                out.add(m);
            });
        }

        // 4. DirectContract records (Brand Direct Hire)
        if (directContractRepository != null) {
            directContractRepository.findAll().forEach(dc -> {
                String code = notBlank(dc.getContractNumber()) ? dc.getContractNumber() : ("DHC-" + dc.getId());
                if (!seenNumbers.add(code)) return;
                String brandName = brandProfileRepository != null && dc.getBrandId() != null
                        ? brandProfileRepository.findById(dc.getBrandId()).map(b -> nvl(b.getBrandName())).orElse("Brand #" + dc.getBrandId())
                        : "Brand #" + dc.getBrandId();
                String st = dc.getContractStatus() != null ? dc.getContractStatus().name() : "";
                boolean secondSigned = dc.getAcceptedAt() != null || "ACCEPTED".equalsIgnoreCase(st) || "ACTIVE".equalsIgnoreCase(st) || "LOCKED".equalsIgnoreCase(st) || "COMPLETED".equalsIgnoreCase(st);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("uid", "DIRECT-" + dc.getId());
                m.put("id", dc.getId());
                m.put("source", "DIRECT_CONTRACT");
                m.put("contractNumber", code);
                m.put("contractType", "BRAND_DIRECT_HIRE");
                m.put("relatedModule", "BRAND_DIRECT_HIRE");
                m.put("relatedRecordId", dc.getCampaignId() != null ? dc.getCampaignId() : dc.getId());
                m.put("title", "Direct Hire Contract (" + code + ")");
                String dcBrandEmail = brandProfileRepository != null && dc.getBrandId() != null
                        ? brandProfileRepository.findById(dc.getBrandId()).map(b -> nvl(b.getAccountEmail())).orElse("")
                        : "";
                String dcProfEmail = dc.getProfessionalId() != null
                        ? userAccountRepository.findById(dc.getProfessionalId()).map(u -> nvl(u.getEmail())).orElse("")
                        : "";
                m.put("firstPartyId", dc.getBrandId());
                m.put("firstPartyName", brandName);
                m.put("firstPartyRole", "BRAND");
                m.put("firstPartyEmail", dcBrandEmail);
                m.put("secondPartyId", dc.getProfessionalId());
                m.put("secondPartyName", nvl(dc.getProfessionalName()));
                m.put("secondPartyRole", "PROFESSIONAL");
                m.put("secondPartyEmail", dcProfEmail);
                m.put("serviceDetails", notBlank(dc.getUsageRights()) ? ("Usage Rights: " + dc.getUsageRights()) : "Direct Hire Collaboration");
                m.put("termsAndConditions", nvl(dc.getContractTerms()));
                m.put("agreedAmount", dc.getAgreedRateInr() != null ? dc.getAgreedRateInr() : BigDecimal.ZERO);
                m.put("contractStatus", st);
                m.put("acceptedByFirstParty", true);
                m.put("acceptedBySecondParty", secondSigned);
                m.put("firstPartySignedAt", dc.getGeneratedAt() != null ? dc.getGeneratedAt().toString() : "");
                m.put("secondPartySignedAt", dc.getAcceptedAt() != null ? dc.getAcceptedAt().toString() : "");
                m.put("firstPartySignatureName", brandName);
                m.put("secondPartySignatureName", secondSigned ? nvl(dc.getProfessionalName()) : "");
                m.put("acceptedAt", dc.getAcceptedAt() != null ? dc.getAcceptedAt().toString() : "");
                m.put("createdAt", dc.getGeneratedAt() != null ? dc.getGeneratedAt().toString() : "");
                out.add(m);
            });
        }

        // 5. ArtistContract records (Casting Studio ↔ Artist)
        if (artistContractRepository != null) {
            artistContractRepository.findAll().forEach(ac -> {
                String code = "CAST-" + ac.getId();
                if (!seenNumbers.add(code)) return;
                CastingCompany ccObj = ac.getCompanyId() != null ? castingCompanyRepository.findById(ac.getCompanyId()).orElse(null) : null;
                String companyName = ccObj != null && notBlank(ccObj.getCompanyName()) ? ccObj.getCompanyName() : ("Casting Studio #" + ac.getCompanyId());
                String companyEmail = ccObj != null ? nvl(ccObj.getCompanyEmail()) : "";
                in.sp.main.entity.ArtistProfile apObj = (artistProfileRepository != null && ac.getArtistId() != null)
                        ? artistProfileRepository.findById(ac.getArtistId()).orElse(null) : null;
                String artistName = notBlank(ac.getActorSignatureName())
                        ? ac.getActorSignatureName()
                        : (apObj != null && notBlank(apObj.getFullName()) ? apObj.getFullName() : ("Artist #" + ac.getArtistId()));
                String artistEmail = apObj != null ? nvl(apObj.getEmail()) : "";
                String projectTitle = castingProjectRepository.findById(ac.getProjectId())
                        .map(pr -> nvl(pr.getProjectTitle())).orElse("Project #" + ac.getProjectId());
                String st = nvl(ac.getContractStatus()).toUpperCase(Locale.ROOT);
                boolean actorSigned = ac.getActorSignedAt() != null || notBlank(ac.getActorSignatureData()) || "SIGNED".equals(st) || "ACTIVE".equals(st) || "COMPLETED".equals(st);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("uid", "CASTING-" + ac.getId());
                m.put("id", ac.getId());
                m.put("source", "CASTING_CONTRACT");
                m.put("contractNumber", code);
                m.put("contractType", "CASTING_ARTIST");
                m.put("relatedModule", "CASTING_CONTRACT");
                m.put("relatedRecordId", ac.getId());
                m.put("title", notBlank(ac.getContractTitle()) ? ac.getContractTitle() : ("Casting Contract — " + projectTitle));
                m.put("firstPartyId", ac.getCompanyId());
                m.put("firstPartyName", companyName);
                m.put("firstPartyRole", "CASTING");
                m.put("firstPartyEmail", companyEmail);
                m.put("secondPartyId", ac.getArtistId());
                m.put("secondPartyName", artistName);
                m.put("secondPartyRole", notBlank(ac.getRoleName()) ? ac.getRoleName() : "ARTIST");
                m.put("secondPartyEmail", artistEmail);
                m.put("serviceDetails", projectTitle + (notBlank(ac.getRoleName()) ? " • Role: " + ac.getRoleName() : "") + (notBlank(ac.getShootingDates()) ? " • Dates: " + ac.getShootingDates() : ""));
                m.put("termsAndConditions", notBlank(ac.getWorkingConditions()) ? ac.getWorkingConditions() : nvl(ac.getNotes()));
                m.put("paymentTerms", nvl(ac.getPaymentTerms()));
                m.put("agreedAmount", ac.getCompensationAmount() != null ? ac.getCompensationAmount() : BigDecimal.ZERO);
                m.put("startDate", ac.getStartDate() != null ? ac.getStartDate().toString() : "");
                m.put("endDate", ac.getEndDate() != null ? ac.getEndDate().toString() : "");
                m.put("contractStatus", st);
                m.put("acceptedByFirstParty", true);
                m.put("acceptedBySecondParty", actorSigned);
                m.put("firstPartySignedAt", ac.getCreatedAt() != null ? ac.getCreatedAt().toString() : "");
                m.put("secondPartySignedAt", ac.getActorSignedAt() != null ? ac.getActorSignedAt().toString() : "");
                m.put("firstPartySignatureName", companyName);
                m.put("secondPartySignatureName", notBlank(ac.getActorSignatureName()) ? ac.getActorSignatureName() : "");
                m.put("secondPartySignatureData", nvl(ac.getActorSignatureData()));
                m.put("acceptedAt", ac.getActorSignedAt() != null ? ac.getActorSignedAt().toString() : "");
                m.put("createdAt", ac.getCreatedAt() != null ? ac.getCreatedAt().toString() : "");
                out.add(m);
            });
        }

        out.sort((a, b) -> String.valueOf(b.getOrDefault("createdAt", "")).compareTo(String.valueOf(a.getOrDefault("createdAt", ""))));
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAccountActivity(Long userId, String email) {
        UserAccount u = null;
        if (userId != null) {
            u = userAccountRepository.findById(userId).orElse(null);
        }
        if (u == null && notBlank(email)) {
            u = userAccountRepository.findByEmailIgnoreCase(email.trim()).orElse(null);
        }
        if (u == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found.");
        }
        final UserAccount account = u;
        Long uid = account.getId();
        String uEmail = nvl(account.getEmail());

        List<Map<String, Object>> activities = new ArrayList<>();

        eventRepository.findAll().stream()
                .filter(e -> e.getOrganizer() != null && Objects.equals(e.getOrganizer().getId(), uid))
                .forEach(e -> activities.add(Map.of(
                        "category", "Event",
                        "title", nvl(e.getEventName()),
                        "subtitle", nvl(e.getCity()) + " • Budget ₹" + (e.getBudget() != null ? e.getBudget() : 0)
                                + (e.getEventDate() != null ? " • Event: " + e.getEventDate() : ""),
                        "status", nvl(e.getStatus()),
                        "date", e.getCreatedAt() != null ? e.getCreatedAt().toString() : (e.getEventDate() != null ? e.getEventDate().toString() : ""),
                        "updatedAt", e.getUpdatedAt() != null ? e.getUpdatedAt().toString() : ""
                )));

        brandCampaignRepository.findAll().stream()
                .filter(c -> c.getBrand() != null && Objects.equals(c.getBrand().getId(), uid))
                .forEach(c -> activities.add(Map.of(
                        "category", "Brand Campaign",
                        "title", nvl(c.getTitle()),
                        "subtitle", "Code: " + nvl(c.getCampaignCode()) + " • Budget ₹" + (c.getTotalBudget() != null ? c.getTotalBudget() : 0),
                        "status", nvl(c.getStatus()),
                        "date", c.getCreatedAt() != null ? c.getCreatedAt().toString() : "",
                        "updatedAt", c.getUpdatedAt() != null ? c.getUpdatedAt().toString() : ""
                )));

        campaignParticipantRepository.findAll().stream()
                .filter(cp -> cp.getProfessional() != null && Objects.equals(cp.getProfessional().getId(), uid))
                .forEach(cp -> activities.add(Map.of(
                        "category", "Brand Collaboration",
                        "title", cp.getCampaign() != null ? nvl(cp.getCampaign().getTitle()) : "Campaign",
                        "subtitle", "Role: Creator / Participant",
                        "status", nvl(cp.getStatus()),
                        "date", cp.getCreatedAt() != null ? cp.getCreatedAt().toString() : "",
                        "updatedAt", cp.getUpdatedAt() != null ? cp.getUpdatedAt().toString() : ""
                )));

        if (notBlank(uEmail)) {
            castingCompanyRepository.findByCompanyEmailIgnoreCase(uEmail).ifPresent(cc -> {
                castingProjectRepository.findByCompanyIdOrderByPostedDateDescIdDesc(cc.getId()).forEach(p -> activities.add(Map.of(
                        "category", "Casting Project",
                        "title", nvl(p.getProjectTitle()),
                        "subtitle", nvl(p.getProjectType()) + " • " + nvl(p.getProjectLanguage()),
                        "status", nvl(p.getStatus()),
                        "date", p.getPostedDate() != null ? p.getPostedDate().toString() : "",
                        "updatedAt", ""
                )));
            });
        }

        venueRepository.findAll().stream()
                .filter(v -> v.getVendor() != null && Objects.equals(v.getVendor().getId(), uid))
                .forEach(v -> activities.add(Map.of(
                        "category", "Venue Listing",
                        "title", nvl(v.getVenueName()),
                        "subtitle", nvl(v.getCity()) + " • ₹" + (v.getPricePerDay() != null ? v.getPricePerDay() : 0) + "/day",
                        "status", !v.isActive() ? (v.isFlagged() ? "BLOCKED" : "SUSPENDED") : "ACTIVE",
                        "date", v.getCreatedAt() != null ? v.getCreatedAt().toString() : "",
                        "updatedAt", v.getUpdatedAt() != null ? v.getUpdatedAt().toString() : ""
                )));

        catServiceRepository.findAll().stream()
                .filter(s -> s.getVendor() != null && Objects.equals(s.getVendor().getId(), uid))
                .forEach(s -> activities.add(Map.of(
                        "category", "Vendor Service",
                        "title", nvl(s.getServiceName()),
                        "subtitle", "Price ₹" + (s.getPrice() != null ? s.getPrice() : 0),
                        "status", s.isActive() ? "ACTIVE" : "INACTIVE",
                        "date", s.getCreatedAt() != null ? s.getCreatedAt().toString() : "",
                        "updatedAt", s.getUpdatedAt() != null ? s.getUpdatedAt().toString() : ""
                )));

        if (audienceBookingRepository != null) {
            audienceBookingRepository.findAll().stream()
                    .filter(b -> b.getUserAccount() != null && Objects.equals(b.getUserAccount().getId(), uid))
                    .forEach(b -> activities.add(Map.of(
                            "category", nvl(b.getBookingType()),
                            "title", nvl(b.getTitle()),
                            "subtitle", "Audience / Event Enquiry",
                            "status", nvl(b.getStatus()),
                            "date", b.getCreatedAt() != null ? b.getCreatedAt().toString() : "",
                            "updatedAt", ""
                    )));
        }

        if (professionalVideoRepository != null) {
            professionalVideoRepository.findAll().stream()
                    .filter(v -> v.getUser() != null && Objects.equals(v.getUser().getId(), uid))
                    .forEach(v -> activities.add(Map.of(
                            "category", "Uploaded Video",
                            "title", nvl(v.getTitle()),
                            "subtitle", "Professional Reel / Promo",
                            "status", "PUBLISHED",
                            "date", v.getUploadedAt() != null ? v.getUploadedAt().toString() : "",
                            "updatedAt", ""
                    )));
        }

        activities.sort((a, b) -> String.valueOf(b.getOrDefault("date", "")).compareTo(String.valueOf(a.getOrDefault("date", ""))));

        List<Map<String, Object>> subscriptions = userSubscriptionRepository.findAll().stream()
                .filter(s -> s.getUser() != null && Objects.equals(s.getUser().getId(), uid))
                .sorted((a, b) -> {
                    String ta = a.getCreatedAt() != null ? a.getCreatedAt().toString() : (a.getStartDate() != null ? a.getStartDate().toString() : "");
                    String tb = b.getCreatedAt() != null ? b.getCreatedAt().toString() : (b.getStartDate() != null ? b.getStartDate().toString() : "");
                    return tb.compareTo(ta);
                })
                .map(s -> Map.<String, Object>of(
                        "planName", s.getPlan() != null ? nvl(s.getPlan().getPlanName()) : "Plan",
                        "status", nvl(s.getStatus()),
                        "totalPaid", s.getTotalPaid() != null ? s.getTotalPaid() : BigDecimal.ZERO,
                        "startDate", s.getStartDate() != null ? s.getStartDate().toString() : "",
                        "endDate", s.getEndDate() != null ? s.getEndDate().toString() : "",
                        "createdAt", s.getCreatedAt() != null ? s.getCreatedAt().toString() : (s.getStartDate() != null ? s.getStartDate().toString() : "")
                ))
                .toList();

        List<Map<String, Object>> payments = new ArrayList<>();
        platformPaymentRepository.findAll().stream()
                .filter(p -> (p.getPayer() != null && Objects.equals(p.getPayer().getId(), uid))
                        || (p.getReceiver() != null && Objects.equals(p.getReceiver().getId(), uid)))
                .forEach(p -> payments.add(Map.of(
                        "ref", nvl(p.getTransactionReference()),
                        "module", nvl(p.getRelatedModule()),
                        "amount", p.getPaidAmount() != null ? p.getPaidAmount() : (p.getTotalAmount() != null ? p.getTotalAmount() : BigDecimal.ZERO),
                        "status", nvl(p.getPaymentStatus()),
                        "description", nvl(p.getDescription()),
                        "createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : (p.getPaymentDate() != null ? p.getPaymentDate().toString() : "")
                )));
        if (notBlank(uEmail)) {
            razorpayTransactionRepository.findAll().stream()
                    .filter(t -> uEmail.equalsIgnoreCase(nvl(t.getPayerEmail())))
                    .forEach(t -> payments.add(Map.of(
                            "ref", nvl(t.getInternalTxnRef()),
                            "module", nvl(t.getModuleType()),
                            "amount", t.getAmountInr() != null ? t.getAmountInr() : BigDecimal.ZERO,
                            "status", nvl(t.getStatus()),
                            "description", "Razorpay " + nvl(t.getRazorpayOrderId()),
                            "createdAt", t.getCreatedAt() != null ? t.getCreatedAt().toString() : ""
                    )));
        }
        payments.sort((a, b) -> String.valueOf(b.getOrDefault("createdAt", "")).compareTo(String.valueOf(a.getOrDefault("createdAt", ""))));

        List<Map<String, Object>> auditLogs = auditLogService.listLogs(null, uid).stream()
                .limit(20)
                .map(l -> Map.<String, Object>of(
                        "action", nvl(String.valueOf(l.getOrDefault("actionType", ""))),
                        "module", nvl(String.valueOf(l.getOrDefault("module", ""))),
                        "notes", nvl(String.valueOf(l.getOrDefault("notes", ""))),
                        "createdAt", nvl(String.valueOf(l.getOrDefault("createdAt", "")))
                ))
                .toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("account", toSafeUserMap(account));
        out.put("activities", activities);
        out.put("subscriptions", subscriptions);
        out.put("payments", payments);
        out.put("auditLogs", auditLogs);
        return out;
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
        boolean isProOrUser = u.getRole() == UserRole.ACTOR || u.getRole() == UserRole.INFLUENCER || u.getRole() == UserRole.USER;
        String docFile = !isProOrUser && notBlank(u.getDocumentFileName()) ? u.getDocumentFileName().trim() : "";
        m.put("documentType", !isProOrUser ? nvl(u.getDocumentType()) : "");
        m.put("documentNumber", !isProOrUser ? nvl(u.getDocumentNumber()) : "");
        m.put("documentFileName", docFile);
        m.put("documentUrl", !docFile.isEmpty() ? ("/api/admin/verifications/" + u.getId() + "/document") : "");
        String mediaUrl = resolveAccountMediaUrl(u);
        m.put("profilePhotoUrl", mediaUrl);
        m.put("logoUrl", mediaUrl);
        m.put("createdAt", u.getCreatedAt() != null ? u.getCreatedAt().toString() : "");
        return m;
    }

    private String resolveAccountMediaUrl(UserAccount u) {
        if (u == null) return "";
        String userPhoto = normalizeMediaUrl(PortalBridgeService.buildPhotoUrl(u.getProfilePhotoFileName()));
        String email = u.getEmail() != null ? u.getEmail().trim() : "";
        UserRole role = u.getRole();
        try {
            if (role == UserRole.ACTOR || role == UserRole.INFLUENCER || role == UserRole.USER) {
                if (notBlank(userPhoto)) return userPhoto;
                if (artistProfileRepository != null && !email.isEmpty()) {
                    for (in.sp.main.entity.ArtistProfile ap : artistProfileRepository.findAllByEmailIgnoreCaseOrderByIdDesc(email)) {
                        if (notBlank(ap.getAvatarUrl())) {
                            return normalizeMediaUrl(ap.getAvatarUrl());
                        }
                    }
                }
                return "";
            }
            if (role == UserRole.CASTING && !email.isEmpty()) {
                String logo = castingCompanyRepository.findByCompanyEmailIgnoreCase(email)
                        .map(CastingCompany::getCompanyLogoPath)
                        .map(AdminMonitoringService::normalizeMediaUrl)
                        .orElse("");
                return notBlank(logo) ? logo : userPhoto;
            }
            if (role == UserRole.PRODUCTION_HOUSE && productionHouseRepository != null) {
                String logo = productionHouseRepository.findByUserAccount(u)
                        .map(ProductionHouse::getLogoUrl)
                        .map(AdminMonitoringService::normalizeMediaUrl)
                        .orElse("");
                if (!notBlank(logo) && !email.isEmpty()) {
                    logo = productionHouseRepository.findByOfficialEmailIgnoreCase(email)
                            .map(ProductionHouse::getLogoUrl)
                            .map(AdminMonitoringService::normalizeMediaUrl)
                            .orElse("");
                }
                return notBlank(logo) ? logo : userPhoto;
            }
            if (role == UserRole.BRAND && brandProfileRepository != null && !email.isEmpty()) {
                String logo = brandProfileRepository.findByAccountEmailIgnoreCase(email)
                        .map(bp -> normalizeMediaUrl(bp.getLogoUrl()))
                        .orElse("");
                return notBlank(logo) ? logo : userPhoto;
            }
            if (role == UserRole.EVENT_MANAGEMENT && organizerProfileRepository != null) {
                String logo = organizerProfileRepository.findByUserAccount(u)
                        .map(OrganizerProfile::getLogoFileName)
                        .filter(AdminMonitoringService::notBlank)
                        .map(fn -> "/api/organizer/media/" + fn.trim())
                        .orElse("");
                return notBlank(logo) ? logo : userPhoto;
            }
            if (role == UserRole.VENDOR) {
                if (vendorProfileRepository != null) {
                    String logo = vendorProfileRepository.findByUserAccount(u)
                            .map(VendorProfile::getLogoFileName)
                            .filter(AdminMonitoringService::notBlank)
                            .map(fn -> "/api/vendors/logo/" + fn.trim())
                            .orElse("");
                    if (notBlank(logo)) return logo;
                }
                String catLogo = catVendorProfileRepository.findByUserAccount(u)
                        .map(CategoryVendorProfile::getLogoFileName)
                        .filter(AdminMonitoringService::notBlank)
                        .map(fn -> "/api/category-vendors/logo/" + fn.trim())
                        .orElse("");
                return notBlank(catLogo) ? catLogo : userPhoto;
            }
        } catch (Exception ignored) {}
        return userPhoto;
    }

    private static String normalizeMediaUrl(String raw) {
        if (!notBlank(raw)) return "";
        String s = raw.trim();
        if (s.startsWith("http://") || s.startsWith("https://") || s.startsWith("/") || s.startsWith("data:")) {
            return s;
        }
        return "/" + s;
    }

    private void notifyUser(UserAccount u, String title, String msg, String type, Long refId) {
        if (u != null) notificationRepository.save(new VendorNotification(u, title, msg, type, refId));
    }

    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }
    private static boolean contains(String val, String q) { return val != null && val.toLowerCase().contains(q); }
    private static String nvl(String s) { return s == null ? "" : s; }
}
