package in.sp.main.controller;

import com.example.demo.model.NetworkConnection;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserFollow;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorNotification;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.CategoryVendorBookingRepository;
import com.example.demo.repository.NetworkConnectionRepository;
import com.example.demo.repository.ProductionCoordinationRequestRepository;
import com.example.demo.repository.ProfessionalAvailabilityRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.UserFollowRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.example.demo.service.InvestorWorkspaceService;
import in.sp.main.entity.*;
import in.sp.main.repository.*;
import in.sp.main.service.CastingMediaJsonHelper;
import in.sp.main.service.FileStorageService;
import in.sp.main.service.NotificationService;
import in.sp.main.service.ProfessionalTypeHelper;
import in.sp.main.service.SessionAuthHelper;
import in.sp.main.service.SimplePdfExportService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Implements Casting Company Dashboard capabilities:
 * Verified Profile + Showreels, Analytics Overview, Post Project + 8-Section Brief, Project Management,
 * Application Pipeline + Ratings/Comments, Smart Search + Actor Verification, Custom Folders,
 * AI & Tier Recommendations, Get Package, and Transaction History.
 */
@RestController
@RequestMapping("/api/dashboard")
public class RecruiterDashboardController {

    private final CastingCompanyRepository companyRepo;
    private final CastingProjectRepository projectRepo;
    private final ProjectApplicationRepository appRepo;
    private final ArtistProfileRepository artistRepo;
    private final ArtistFolderRepository folderRepo;
    private final ArtistFolderItemRepository folderItemRepo;
    private final ContactPortfolioHistoryRepository historyRepo;
    private final SubscriptionPassRepository passRepo;
    private final SubscriptionPaymentRepository paymentRepo;
    private final CompanyNotificationRepository notificationRepo;
    private final SearchHistoryEntryRepository searchHistoryRepo;
    private final AuditionScheduleRepository auditionRepo;
    private final CastingTeamMemberRepository teamRepo;
    private final ArtistContractRepository contractRepo;
    private final ProductionExpenseRepository expenseRepo;
    private final FileStorageService fileStorage;
    private final NotificationService notificationService;
    private final SessionAuthHelper authHelper;
    private final CastingMediaJsonHelper mediaJsonHelper;
    private final InvestorWorkspaceService investorWorkspaceService;
    private final ActingRequirementRepository actingReqRepo;
    private final ProductionCoordinationRequestRepository coordRequestRepo;
    private final CategoryVendorBookingRepository vendorBookingRepo;
    private final UserAccountRepository userAccountRepo;
    private final com.example.demo.repository.FundraisingRequestRepository fundraisingRepo;
    private final SimplePdfExportService pdfExportService;
    private final ProfessionalTypeHelper profTypeHelper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProfessionalAvailabilityRepository availabilityRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UserFollowRepository userFollowRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private NetworkConnectionRepository networkConnectionRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private VendorNotificationRepository vendorNotificationRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.FaceRequestRepository faceRequestRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.UserDashboardFlowService userDashboardFlowService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.AuditionInviteRepository frInviteRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.ShortlistedProfileRepository frShortlistRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.BookingOfferRepository frBookingOfferRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.CastingCallPostRepository frCallPostRepo;

    public RecruiterDashboardController(CastingCompanyRepository companyRepo,
                                      CastingProjectRepository projectRepo,
                                      ProjectApplicationRepository appRepo,
                                      ArtistProfileRepository artistRepo,
                                      ArtistFolderRepository folderRepo,
                                      ArtistFolderItemRepository folderItemRepo,
                                      ContactPortfolioHistoryRepository historyRepo,
                                      SubscriptionPassRepository passRepo,
                                      SubscriptionPaymentRepository paymentRepo,
                                      CompanyNotificationRepository notificationRepo,
                                      SearchHistoryEntryRepository searchHistoryRepo,
                                      AuditionScheduleRepository auditionRepo,
                                      CastingTeamMemberRepository teamRepo,
                                      ArtistContractRepository contractRepo,
                                      ProductionExpenseRepository expenseRepo,
                                      FileStorageService fileStorage,
                                      NotificationService notificationService,
                                      SessionAuthHelper authHelper,
                                      CastingMediaJsonHelper mediaJsonHelper,
                                      InvestorWorkspaceService investorWorkspaceService,
                                      ActingRequirementRepository actingReqRepo,
                                      ProductionCoordinationRequestRepository coordRequestRepo,
                                      CategoryVendorBookingRepository vendorBookingRepo,
                                      UserAccountRepository userAccountRepo,
                                      com.example.demo.repository.FundraisingRequestRepository fundraisingRepo,
                                      SimplePdfExportService pdfExportService,
                                      ProfessionalTypeHelper profTypeHelper) {
        this.companyRepo = companyRepo;
        this.projectRepo = projectRepo;
        this.appRepo = appRepo;
        this.artistRepo = artistRepo;
        this.folderRepo = folderRepo;
        this.folderItemRepo = folderItemRepo;
        this.historyRepo = historyRepo;
        this.passRepo = passRepo;
        this.paymentRepo = paymentRepo;
        this.notificationRepo = notificationRepo;
        this.searchHistoryRepo = searchHistoryRepo;
        this.auditionRepo = auditionRepo;
        this.teamRepo = teamRepo;
        this.contractRepo = contractRepo;
        this.expenseRepo = expenseRepo;
        this.fileStorage = fileStorage;
        this.notificationService = notificationService;
        this.authHelper = authHelper;
        this.mediaJsonHelper = mediaJsonHelper;
        this.investorWorkspaceService = investorWorkspaceService;
        this.actingReqRepo = actingReqRepo;
        this.coordRequestRepo = coordRequestRepo;
        this.vendorBookingRepo = vendorBookingRepo;
        this.userAccountRepo = userAccountRepo;
        this.fundraisingRepo = fundraisingRepo;
        this.pdfExportService = pdfExportService;
        this.profTypeHelper = profTypeHelper;
    }

    @GetMapping("/overview")
    public ResponseEntity<?> getOverview(HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean isTeamMember = authHelper.isTeamMemberSession(session);
        List<CastingProject> projects = authHelper.filterProjectsForSession(
                projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId()), session);
        List<ArtistProfile> allArtists = artistRepo.findAll();
        long verifiedActors = allArtists.stream().filter(ArtistProfile::isProfileVerified).count();
        Map<Long, ArtistProfile> artistById = allArtists.stream()
                .collect(Collectors.toMap(ArtistProfile::getId, a -> a));
        long activeProjects = projects.stream().filter(p -> "ACTIVE".equalsIgnoreCase(p.getStatus())).count();
        long profilesViewed = historyRepo.findByCompanyIdOrderByViewedAtDesc(company.getId()).stream()
                .filter(h -> ("PORTFOLIO_VIEW".equalsIgnoreCase(h.getViewType()) || "CONTACT_VIEW".equalsIgnoreCase(h.getViewType()))
                        && artistById.containsKey(h.getArtistId()))
                .count();
        List<CompanyNotification> notifications = notificationRepo.findByCompanyIdOrderByCreatedAtDesc(company.getId());
        long unreadCount = notificationRepo.countByCompanyIdAndReadFlagFalse(company.getId());
        List<Long> projectIds = projects.stream().map(CastingProject::getId).toList();
        Set<Long> allowedProjectSet = new HashSet<>(projectIds);
        List<ProjectApplication> allApps = projectIds.isEmpty() ? List.of() : appRepo.findByProjectIdInOrderByAppliedAtDesc(projectIds);
        long shortlistedCount = allApps.stream().filter(pa -> "SHORTLISTED".equalsIgnoreCase(pa.getStatus())).count();
        long selectedCount = allApps.stream().filter(pa -> "SELECTED".equalsIgnoreCase(pa.getStatus()) && !pa.isBackupCandidate()).count();

        List<AuditionSchedule> auditions = auditionRepo.findByCompanyIdOrderByAuditionDateAscIdDesc(company.getId()).stream()
                .filter(au -> !isTeamMember || allowedProjectSet.contains(au.getProjectId()))
                .toList();
        long upcomingAuditionsCount = auditions.stream()
                .filter(au -> "SCHEDULED".equalsIgnoreCase(au.getStatus()) || "RESCHEDULED".equalsIgnoreCase(au.getStatus()))
                .filter(au -> au.getAuditionDate() != null && !au.getAuditionDate().isBefore(LocalDate.now()))
                .count();
        long favoriteActorsCount = folderItemRepo.findByCompanyIdOrderBySavedAtDesc(company.getId())
                .stream().map(ArtistFolderItem::getArtistId).distinct().count();
        long teamMembersCount = isTeamMember ? 0L : teamRepo.findByCompanyIdOrderByIdDesc(company.getId()).size();
        long activeContractsCount = contractRepo.findByCompanyIdOrderByIdDesc(company.getId())
                .stream()
                .filter(c -> !isTeamMember || allowedProjectSet.contains(c.getProjectId()))
                .filter(c -> !"TERMINATED".equalsIgnoreCase(c.getContractStatus())).count();

        Map<Long, CastingProject> projectById = projects.stream()
                .collect(Collectors.toMap(CastingProject::getId, p -> p));

        List<Map<String, Object>> recentActivities = new ArrayList<>();
        allApps.stream().limit(4).forEach(pa -> {
            ArtistProfile a = artistById.get(pa.getArtistId());
            CastingProject p = projectById.get(pa.getProjectId());
            Map<String, Object> act = new LinkedHashMap<>();
            act.put("type", "APPLICATION");
            act.put("title", (a != null ? a.getFullName() : "Artist") + " — " + pa.getStatus());
            act.put("subtitle", (p != null ? p.getProjectTitle() : "Project") + " (" + pa.getRoleName() + ")");
            act.put("timestamp", pa.getAppliedAt() != null ? pa.getAppliedAt().toString() : LocalDate.now().toString());
            recentActivities.add(act);
        });
        auditions.stream().limit(3).forEach(au -> {
            ArtistProfile a = artistById.get(au.getArtistId());
            CastingProject p = projectById.get(au.getProjectId());
            Map<String, Object> act = new LinkedHashMap<>();
            act.put("type", "AUDITION");
            act.put("title", au.getAuditionMode() + " Audition (" + au.getStatus() + "): " + (a != null ? a.getFullName() : "Artist"));
            act.put("subtitle", (p != null ? p.getProjectTitle() : "Project") + " on " + au.getAuditionDate() + " at " + au.getAuditionTime());
            act.put("timestamp", au.getAuditionDate() != null ? au.getAuditionDate().toString() : "");
            recentActivities.add(act);
        });

        List<Map<String, Object>> monthlyChart = new ArrayList<>();
        DateTimeFormatter mFmt = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);
        YearMonth nowYm = YearMonth.now();
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = nowYm.minusMonths(i);
            long appsInMonth = allApps.stream().filter(a -> a.getAppliedAt() != null && YearMonth.from(a.getAppliedAt()).equals(ym)).count();
            long audsInMonth = auditions.stream().filter(a -> a.getAuditionDate() != null && YearMonth.from(a.getAuditionDate()).equals(ym)).count();
            monthlyChart.add(Map.of(
                    "label", ym.format(mFmt),
                    "applications", appsInMonth,
                    "auditions", audsInMonth
            ));
        }

        Map<String, Long> appsByStatus = new LinkedHashMap<>();
        appsByStatus.put("APPLIED", allApps.stream().filter(a -> "APPLIED".equalsIgnoreCase(a.getStatus())).count());
        appsByStatus.put("SHORTLISTED", shortlistedCount);
        appsByStatus.put("INVITED", allApps.stream().filter(a -> "INVITED".equalsIgnoreCase(a.getStatus())).count());
        appsByStatus.put("SELECTED", selectedCount);
        appsByStatus.put("REJECTED", allApps.stream().filter(a -> "REJECTED".equalsIgnoreCase(a.getStatus())).count());

        Map<String, Long> actorsByCategory = allArtists.stream()
                .collect(Collectors.groupingBy(a -> a.getCategory() != null ? a.getCategory() : "Other", LinkedHashMap::new, Collectors.counting()));

        List<Map<String, Object>> projectSummaries = projects.stream().map(p -> toProjectSummary(p, company)).toList();

        long publishedRequirementsCount = actingReqRepo.countByCompanyIdAndStatusIgnoreCase(company.getId(), "PUBLISHED");
        long pendingEventRequestsCount = coordRequestRepo.countByCompanyIdAndStatusIgnoreCase(company.getId(), "PENDING");
        long pendingVendorRequestsCount = company.getCompanyEmail() == null ? 0L : userAccountRepo
                .findByEmailAndRole(company.getCompanyEmail().trim().toLowerCase(Locale.ROOT), UserRole.CASTING)
                .map(u -> vendorBookingRepo.findByOrganizerOrderByIdDesc(u).stream()
                        .filter(b -> "ENQUIRY".equalsIgnoreCase(b.getStatus()) || "QUOTED".equalsIgnoreCase(b.getStatus()))
                        .count())
                .orElse(0L);
        BigDecimal totalProjectBudget = projects.stream()
                .map(CastingProject::getTotalEstimatedBudget)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalInvestmentRequired = projects.stream()
                .filter(CastingProject::isRequiresExternalInvestment)
                .map(p -> p.getRequiredInvestmentAmount() != null ? p.getRequiredInvestmentAmount() : p.getFundingGoal())
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalAmountRaised = projects.stream()
                .map(p -> {
                    BigDecimal raised = p.getAmountRaised() != null ? p.getAmountRaised() : BigDecimal.ZERO;
                    BigDecimal prior = p.getAlreadyRaisedAmount() != null ? p.getAlreadyRaisedAmount() : BigDecimal.ZERO;
                    return raised.compareTo(BigDecimal.ZERO) > 0 ? raised : prior;
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long pendingFundraisingApprovalsCount = fundraisingRepo.countByCompanyIdAndStatusIgnoreCase(company.getId(), "PENDING_APPROVAL");

        Map<String, Object> companyMap = toCompanyMapWithLiveFollowers(company);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("company", companyMap);
        Map<String, Object> sessionTeamMember = authHelper.resolveSessionTeamMemberMap(session);
        if (sessionTeamMember != null) {
            response.put("teamMember", sessionTeamMember);
        }
        response.put("activeProjectsCount", activeProjects);
        response.put("totalProjectsCount", projects.size());
        response.put("publishedRequirementsCount", publishedRequirementsCount);
        response.put("profilesViewedCount", profilesViewed);
        response.put("totalActorsCount", allArtists.size());
        response.put("verifiedActorsCount", verifiedActors);
        Set<String> ovInvitedArtists = new HashSet<>();
        if (frInviteRepo != null) {
            for (CastingProject p : projects) {
                if (p.getSourceFaceRequestId() != null) {
                    frInviteRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(p.getSourceFaceRequestId())
                            .forEach(inv -> {
                                if (inv.getArtist() != null && inv.getArtist().getId() != null) {
                                    ovInvitedArtists.add(p.getId() + "|" + inv.getArtist().getId());
                                }
                            });
                }
            }
        }
        long organicApplicationsCount = allApps.stream()
                .filter(pa -> {
                    String st = pa.getStatus() == null ? "" : pa.getStatus().trim().toUpperCase(Locale.ROOT);
                    return !"INVITED".equals(st) && !"AUDITION_INVITED".equals(st)
                            && !ovInvitedArtists.contains(pa.getProjectId() + "|" + pa.getArtistId());
                })
                .count();
        response.put("totalApplicationsCount", organicApplicationsCount);
        response.put("shortlistedCount", shortlistedCount);
        response.put("selectedCount", selectedCount);
        response.put("upcomingAuditionsCount", upcomingAuditionsCount);
        boolean canEvent = authHelper.hasTeamPermission(session, "EVENT_MODULE");
        boolean canVendor = authHelper.hasTeamPermission(session, "VENDOR_MODULE");
        boolean canInvestor = authHelper.hasTeamPermission(session, "INVESTOR_MODULE");
        long incomingFaceRequestsCount = faceRequestRepo != null
                ? faceRequestRepo.countByCastingCompanyIdAndStatusIgnoreCase(company.getId(), "SENT")
                : 0L;
        response.put("incomingFaceRequestsCount", incomingFaceRequestsCount);
        response.put("pendingEventRequestsCount", canEvent ? pendingEventRequestsCount : 0L);
        response.put("pendingVendorRequestsCount", canVendor ? pendingVendorRequestsCount : 0L);
        response.put("totalProjectBudget", isTeamMember ? BigDecimal.ZERO : totalProjectBudget);
        response.put("totalInvestmentRequired", BigDecimal.ZERO);
        response.put("totalAmountRaised", BigDecimal.ZERO);
        response.put("pendingFundraisingApprovalsCount", 0L);
        response.put("favoriteActorsCount", favoriteActorsCount);
        response.put("teamMembersCount", teamMembersCount);
        response.put("activeContractsCount", activeContractsCount);
        response.put("unreadNotifications", unreadCount);
        response.put("notifications", notifications.stream().limit(12).toList());
        response.put("recentProjects", projectSummaries.stream().limit(6).toList());
        response.put("recentActivities", recentActivities.stream().limit(8).toList());
        response.put("chartData", Map.of(
                "monthlyActivity", monthlyChart,
                "applicationsByStatus", appsByStatus,
                "actorsByCategory", actorsByCategory
        ));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/followers")
    public ResponseEntity<?> getFollowers(HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        Optional<UserAccount> studioUserOpt = resolveStudioUserAccount(company);
        List<UserFollow> rawFollows = resolveLiveFollowers(company);
        List<UserFollow> rawFollowing = resolveLiveFollowing(company);
        Set<Long> myFollowingIds = rawFollowing.stream()
                .map(f -> f.getFollowing().getId())
                .collect(Collectors.toSet());
        Set<Long> followerIds = rawFollows.stream()
                .map(f -> f.getFollower().getId())
                .collect(Collectors.toSet());

        List<Map<String, Object>> followers = rawFollows.stream()
                .map(f -> toSocialUserSummary(
                        f.getFollower(),
                        myFollowingIds.contains(f.getFollower().getId()),
                        true,
                        "followedAt",
                        f.getCreatedAt()
                ))
                .toList();

        List<Map<String, Object>> following = rawFollowing.stream()
                .map(f -> toSocialUserSummary(
                        f.getFollowing(),
                        true,
                        followerIds.contains(f.getFollowing().getId()),
                        "followedAt",
                        f.getCreatedAt()
                ))
                .toList();

        List<Map<String, Object>> incomingRequests = new ArrayList<>();
        List<Map<String, Object>> outgoingRequests = new ArrayList<>();
        Set<Long> pendingUserIds = new HashSet<>();
        Set<Long> connectedUserIds = new HashSet<>();

        if (studioUserOpt.isPresent() && networkConnectionRepo != null) {
            UserAccount studioUser = studioUserOpt.get();
            for (NetworkConnection nc : networkConnectionRepo.findAcceptedForUser(studioUser)) {
                UserAccount other = nc.getRequester().getId().equals(studioUser.getId()) ? nc.getRecipient() : nc.getRequester();
                if (other != null) connectedUserIds.add(other.getId());
            }
            for (NetworkConnection nc : networkConnectionRepo.findByRecipientAndStatusOrderByCreatedAtDesc(studioUser, "PENDING")) {
                UserAccount reqUser = nc.getRequester();
                if (reqUser == null || reqUser.isSuspended()) continue;
                pendingUserIds.add(reqUser.getId());
                Map<String, Object> row = new LinkedHashMap<>(toSocialUserSummary(
                        reqUser,
                        myFollowingIds.contains(reqUser.getId()),
                        followerIds.contains(reqUser.getId()),
                        "requestedAt",
                        nc.getCreatedAt()
                ));
                row.put("requestId", nc.getId());
                row.put("requestType", "CONNECTION_AND_FOLLOW");
                incomingRequests.add(row);
            }
            for (NetworkConnection nc : networkConnectionRepo.findByRequesterAndStatusOrderByCreatedAtDesc(studioUser, "PENDING")) {
                UserAccount recUser = nc.getRecipient();
                if (recUser == null || recUser.isSuspended()) continue;
                pendingUserIds.add(recUser.getId());
                Map<String, Object> row = new LinkedHashMap<>(toSocialUserSummary(
                        recUser,
                        myFollowingIds.contains(recUser.getId()),
                        followerIds.contains(recUser.getId()),
                        "requestedAt",
                        nc.getCreatedAt()
                ));
                row.put("requestId", nc.getId());
                outgoingRequests.add(row);
            }
        }

        Long studioUserId = studioUserOpt.map(UserAccount::getId).orElse(-1L);
        List<Map<String, Object>> discover = userAccountRepo.findAll().stream()
                .filter(u -> !u.getId().equals(studioUserId))
                .filter(u -> u.getRole() != UserRole.ADMIN && !u.isSuspended())
                .filter(u -> u.getVerificationStatus() == VerificationStatus.APPROVED)
                .limit(60)
                .map(u -> {
                    Map<String, Object> row = new LinkedHashMap<>(toSocialUserSummary(
                            u,
                            myFollowingIds.contains(u.getId()),
                            followerIds.contains(u.getId()),
                            "followedAt",
                            null
                    ));
                    row.put("connectionStatus", connectedUserIds.contains(u.getId()) ? "ACCEPTED"
                            : (pendingUserIds.contains(u.getId()) ? "PENDING" : "NONE"));
                    return row;
                })
                .toList();

        if (!activePass) {
            followers = followers.stream().map(authHelper::redactLockedTalentMap).toList();
            following = following.stream().map(authHelper::redactLockedTalentMap).toList();
            incomingRequests = incomingRequests.stream().map(authHelper::redactLockedTalentMap).toList();
            outgoingRequests = outgoingRequests.stream().map(authHelper::redactLockedTalentMap).toList();
            discover = discover.stream().map(authHelper::redactLockedTalentMap).toList();
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("hasActivePass", activePass);
        out.put("followersCount", followers.size());
        out.put("followers", followers);
        out.put("followingCount", following.size());
        out.put("following", following);
        out.put("incomingRequestsCount", incomingRequests.size());
        out.put("incomingRequests", incomingRequests);
        out.put("outgoingRequestsCount", outgoingRequests.size());
        out.put("outgoingRequests", outgoingRequests);
        out.put("discover", discover);
        return ResponseEntity.ok(out);
    }

    @PostMapping("/social/requests/{requestId}/accept")
    @Transactional
    public ResponseEntity<?> acceptFollowOrConnectRequest(@PathVariable("requestId") Long requestId, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        UserAccount studioUser = resolveStudioUserAccount(company)
                .orElseThrow(() -> new IllegalStateException("Studio user account not found."));
        if (networkConnectionRepo == null) {
            throw new IllegalStateException("Network connection repository is unavailable.");
        }
        NetworkConnection nc = networkConnectionRepo.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Follow / connection request not found."));
        if (nc.getRecipient() == null || !nc.getRecipient().getId().equals(studioUser.getId())) {
            throw new SecurityException("Only the recipient studio can accept this request.");
        }
        nc.setStatus("ACCEPTED");
        nc.setRespondedAt(LocalDateTime.now());
        networkConnectionRepo.save(nc);

        UserAccount requester = nc.getRequester();
        if (userFollowRepo != null && requester != null && userFollowRepo.findByFollowerAndFollowing(requester, studioUser).isEmpty()) {
            userFollowRepo.save(new UserFollow(requester, studioUser));
            toCompanyMapWithLiveFollowers(company);
        }
        if (vendorNotificationRepo != null && requester != null) {
            vendorNotificationRepo.save(new VendorNotification(
                    requester,
                    "Follow / Connection Request Accepted",
                    company.getCompanyName() + " accepted your request. You are now connected!",
                    "CONNECTION_ACCEPTED",
                    nc.getId()
            ));
        }
        return ResponseEntity.ok(Map.of(
                "status", "ACCEPTED",
                "requestId", nc.getId(),
                "followersCount", resolveLiveFollowers(company).size(),
                "followingCount", resolveLiveFollowing(company).size(),
                "followRequestsCount", resolvePendingRequestsCount(company)
        ));
    }

    @PostMapping("/social/requests/{requestId}/decline")
    @Transactional
    public ResponseEntity<?> declineFollowOrConnectRequest(@PathVariable("requestId") Long requestId, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        UserAccount studioUser = resolveStudioUserAccount(company)
                .orElseThrow(() -> new IllegalStateException("Studio user account not found."));
        if (networkConnectionRepo == null) {
            throw new IllegalStateException("Network connection repository is unavailable.");
        }
        NetworkConnection nc = networkConnectionRepo.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Follow / connection request not found."));
        if (nc.getRecipient() == null || !nc.getRecipient().getId().equals(studioUser.getId())) {
            throw new SecurityException("Only the recipient studio can decline this request.");
        }
        nc.setStatus("DECLINED");
        nc.setRespondedAt(LocalDateTime.now());
        networkConnectionRepo.save(nc);
        return ResponseEntity.ok(Map.of(
                "status", "DECLINED",
                "requestId", nc.getId(),
                "followRequestsCount", resolvePendingRequestsCount(company)
        ));
    }

    @PostMapping("/social/follow/{targetUserId}")
    @Transactional
    public ResponseEntity<?> followUser(@PathVariable("targetUserId") Long targetUserId, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        UserAccount studioUser = resolveStudioUserAccount(company)
                .orElseThrow(() -> new IllegalStateException("Studio user account not found."));
        UserAccount target = userAccountRepo.findById(targetUserId)
                .orElseThrow(() -> new IllegalArgumentException("Target user not found."));
        if (studioUser.getId().equals(target.getId())) {
            throw new IllegalArgumentException("Cannot follow your own studio account.");
        }
        if (userFollowRepo != null && userFollowRepo.findByFollowerAndFollowing(studioUser, target).isEmpty()) {
            userFollowRepo.save(new UserFollow(studioUser, target));
            if (vendorNotificationRepo != null) {
                vendorNotificationRepo.save(new VendorNotification(
                        target,
                        "New Follower",
                        company.getCompanyName() + " (Casting Studio) started following you.",
                        "NEW_FOLLOWER",
                        studioUser.getId()
                ));
            }
            if (target.getRole() == UserRole.CASTING && target.getEmail() != null) {
                long cnt = userFollowRepo.countByFollowing(target);
                companyRepo.findByCompanyEmailIgnoreCase(target.getEmail()).ifPresent(tc -> {
                    tc.setFollowersCount((int) Math.max(0L, cnt));
                    companyRepo.save(tc);
                });
            }
        }
        return ResponseEntity.ok(Map.of(
                "following", true,
                "followingCount", resolveLiveFollowing(company).size()
        ));
    }

    @DeleteMapping("/social/follow/{targetUserId}")
    @Transactional
    public ResponseEntity<?> unfollowUser(@PathVariable("targetUserId") Long targetUserId, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        UserAccount studioUser = resolveStudioUserAccount(company)
                .orElseThrow(() -> new IllegalStateException("Studio user account not found."));
        UserAccount target = userAccountRepo.findById(targetUserId)
                .orElseThrow(() -> new IllegalArgumentException("Target user not found."));
        if (userFollowRepo != null) {
            userFollowRepo.findByFollowerAndFollowing(studioUser, target).ifPresent(userFollowRepo::delete);
            if (target.getRole() == UserRole.CASTING && target.getEmail() != null) {
                long cnt = userFollowRepo.countByFollowing(target);
                companyRepo.findByCompanyEmailIgnoreCase(target.getEmail()).ifPresent(tc -> {
                    tc.setFollowersCount((int) Math.max(0L, cnt));
                    companyRepo.save(tc);
                });
            }
        }
        return ResponseEntity.ok(Map.of(
                "following", false,
                "followingCount", resolveLiveFollowing(company).size()
        ));
    }

    @PostMapping("/social/connect/{targetUserId}")
    @Transactional
    public ResponseEntity<?> sendStudioConnectRequest(@PathVariable("targetUserId") Long targetUserId, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        UserAccount studioUser = resolveStudioUserAccount(company)
                .orElseThrow(() -> new IllegalStateException("Studio user account not found."));
        UserAccount target = userAccountRepo.findById(targetUserId)
                .orElseThrow(() -> new IllegalArgumentException("Target user not found."));
        if (studioUser.getId().equals(target.getId())) {
            throw new IllegalArgumentException("Cannot connect with yourself.");
        }
        if (networkConnectionRepo == null) {
            throw new IllegalStateException("Network connection repository is unavailable.");
        }
        List<NetworkConnection> existing = networkConnectionRepo.findBetweenUsers(studioUser, target);
        Optional<NetworkConnection> accepted = existing.stream()
                .filter(nc -> "ACCEPTED".equalsIgnoreCase(nc.getStatus()))
                .findFirst();
        if (accepted.isPresent()) {
            return ResponseEntity.ok(Map.of("status", "ACCEPTED", "requestId", accepted.get().getId()));
        }
        Optional<NetworkConnection> inversePending = existing.stream()
                .filter(nc -> "PENDING".equalsIgnoreCase(nc.getStatus()) && nc.getRequester().getId().equals(target.getId()))
                .findFirst();
        if (inversePending.isPresent()) {
            NetworkConnection nc = inversePending.get();
            nc.setStatus("ACCEPTED");
            nc.setRespondedAt(LocalDateTime.now());
            networkConnectionRepo.save(nc);
            if (vendorNotificationRepo != null) {
                vendorNotificationRepo.save(new VendorNotification(
                        target,
                        "Connection Request Accepted",
                        company.getCompanyName() + " accepted your request.",
                        "CONNECTION_ACCEPTED",
                        nc.getId()
                ));
            }
            return ResponseEntity.ok(Map.of("status", "ACCEPTED", "requestId", nc.getId()));
        }
        NetworkConnection nc = networkConnectionRepo.findByRequesterAndRecipient(studioUser, target)
                .orElseGet(NetworkConnection::new);
        nc.setRequester(studioUser);
        nc.setRecipient(target);
        nc.setStatus("PENDING");
        nc.setCreatedAt(LocalDateTime.now());
        nc.setRespondedAt(null);
        NetworkConnection saved = networkConnectionRepo.save(nc);
        if (vendorNotificationRepo != null) {
            vendorNotificationRepo.save(new VendorNotification(
                    target,
                    "New Connection Request",
                    company.getCompanyName() + " (Casting Studio) sent you a connection request.",
                    "CONNECTION_REQUEST",
                    saved.getId()
            ));
        }
        return ResponseEntity.ok(Map.of("status", "PENDING", "requestId", saved.getId()));
    }

    @PutMapping("/profile")
    public ResponseEntity<?> updateProfile(@RequestBody Map<String, String> body, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        if (body.containsKey("representativeName")) company.setRepresentativeName(body.get("representativeName").trim());
        if (body.containsKey("companyDescription")) company.setCompanyDescription(body.get("companyDescription").trim());
        if (body.containsKey("website")) company.setWebsite(body.get("website").trim());
        if (body.containsKey("city")) company.setCity(body.get("city").trim());
        if (body.containsKey("contactNumber")) company.setContactNumber(body.get("contactNumber").trim());
        if (body.containsKey("talentSought")) company.setTalentSought(body.get("talentSought").trim());
        if (body.containsKey("companyLogoPath") && body.get("companyLogoPath") != null && !body.get("companyLogoPath").isBlank()) {
            company.setCompanyLogoPath(body.get("companyLogoPath").trim());
        }
        if (body.containsKey("showreelVideosJson")) company.setShowreelVideosJson(body.get("showreelVideosJson"));
        if (body.containsKey("portfolioPhotosJson")) company.setPortfolioPhotosJson(body.get("portfolioPhotosJson"));
        CastingCompany saved = companyRepo.save(company);
        return ResponseEntity.ok(Map.of("company", authHelper.toSafeCompanyMap(saved)));
    }

    @PostMapping(value = "/profile/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadProfileLogo(@RequestParam("file") MultipartFile file, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Please select an image file."));
        }
        String ct = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        String orig = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        boolean isImg = ct.startsWith("image/") || orig.matches(".*\\.(png|jpe?g|gif|webp|avif|bmp)$");
        if (!isImg) {
            return ResponseEntity.badRequest().body(Map.of("error", "Only image files (JPG, PNG, WEBP, GIF) are supported."));
        }
        String url = fileStorage.store(file, "logos");
        company.setCompanyLogoPath(url);
        CastingCompany saved = companyRepo.save(company);
        if (saved.getCompanyEmail() != null) {
            userAccountRepo.findByEmailIgnoreCase(saved.getCompanyEmail().trim()).ifPresent(u -> {
                u.setProfilePhotoFileName(url);
                userAccountRepo.save(u);
            });
        }
        return ResponseEntity.ok(Map.of("url", url, "company", authHelper.toSafeCompanyMap(saved)));
    }

    @PostMapping(value = "/profile/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadProfilePhoto(@RequestParam("file") MultipartFile file, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        String url = fileStorage.store(file, "portfolio");
        return ResponseEntity.ok(Map.of("url", url));
    }

    @PostMapping(value = "/profile/movies-reels", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> addMovieOrReel(
            @RequestParam("title") String title,
            @RequestParam(value = "category", defaultValue = "Movie") String category,
            @RequestParam(value = "genre", required = false) String genre,
            @RequestParam(value = "releaseYear", required = false) String releaseYear,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "videoUrl", required = false) String externalVideoUrl,
            @RequestParam(value = "videoFile", required = false) MultipartFile videoFile,
            @RequestParam(value = "posterFile", required = false) MultipartFile posterFile,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        String cleanTitle = title == null ? "" : title.trim();
        if (cleanTitle.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Title is required."));
        }

        String storedVideoUrl = null;
        if (videoFile != null && !videoFile.isEmpty()) {
            storedVideoUrl = fileStorage.store(videoFile, "reels");
        } else if (externalVideoUrl != null && !externalVideoUrl.isBlank()) {
            String trimmedUrl = externalVideoUrl.trim();
            String lower = trimmedUrl.toLowerCase(Locale.ROOT);
            if (!lower.startsWith("http://") && !lower.startsWith("https://") && !lower.startsWith("/")) {
                return ResponseEntity.badRequest().body(Map.of("error", "Video URL must start with http://, https://, or /."));
            }
            storedVideoUrl = trimmedUrl;
        }

        String storedPosterUrl = null;
        if (posterFile != null && !posterFile.isEmpty()) {
            storedPosterUrl = fileStorage.store(posterFile, "posters");
        }

        if ((storedVideoUrl == null || storedVideoUrl.isBlank()) && (storedPosterUrl == null || storedPosterUrl.isBlank())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Upload a video file, paste a video/reel link, or upload a movie poster."));
        }

        List<Map<String, Object>> current = mediaJsonHelper.parseVideos(company.getShowreelVideosJson());
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("id", UUID.randomUUID().toString().substring(0, 8));
        String cleanCategory = category == null || category.isBlank() ? "Movie" : category.trim();
        String cleanGenre = genre == null || genre.isBlank() ? cleanCategory : genre.trim();
        entry.put("title", cleanTitle);
        entry.put("category", cleanCategory);
        entry.put("genre", cleanGenre);
        entry.put("releaseYear", releaseYear == null ? "" : releaseYear.trim());
        entry.put("description", description == null ? "" : description.trim());
        entry.put("thumb", storedPosterUrl != null ? storedPosterUrl : (company.getCompanyLogoPath() != null ? company.getCompanyLogoPath() : ""));
        entry.put("url", storedVideoUrl != null ? storedVideoUrl : "");
        entry.put("createdAt", LocalDate.now().toString());
        current.add(0, entry);
        company.setShowreelVideosJson(mediaJsonHelper.toJson(current));

        if (storedPosterUrl != null) {
            List<String> photos = mediaJsonHelper.parsePhotos(company.getPortfolioPhotosJson());
            if (!photos.contains(storedPosterUrl)) {
                photos.add(0, storedPosterUrl);
                company.setPortfolioPhotosJson(mediaJsonHelper.toPhotosJson(photos));
            }
        }

        CastingCompany saved = companyRepo.save(company);
        notificationService.notifyCompany(saved.getId(), saved.getCompanyEmail(),
                "Movie / Reel Published to Profile",
                "'" + cleanTitle + "' (" + entry.get("category") + ") is now live on your studio profile across all dashboards.");
        if (userDashboardFlowService != null) {
            userDashboardFlowService.notifyMovieReleaseToUsers(saved.getCompanyName(), cleanTitle, cleanCategory, saved.getId());
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "'" + cleanTitle + "' added to your Studio Profile!",
                "movieReel", entry,
                "moviesAndReels", current,
                "company", authHelper.toSafeCompanyMap(saved)
        ));
    }

    @DeleteMapping("/profile/movies-reels/{itemId}")
    public ResponseEntity<?> deleteMovieOrReel(@PathVariable("itemId") String itemId, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        List<Map<String, Object>> current = mediaJsonHelper.parseVideos(company.getShowreelVideosJson());
        List<Map<String, Object>> remaining = new ArrayList<>();
        boolean removed = false;
        for (int i = 0; i < current.size(); i++) {
            Map<String, Object> item = current.get(i);
            String id = String.valueOf(item.getOrDefault("id", "idx-" + i));
            if (!removed && (id.equals(itemId) || ("idx-" + i).equals(itemId))) {
                removed = true;
                continue;
            }
            remaining.add(item);
        }
        if (!removed) {
            return ResponseEntity.notFound().build();
        }
        company.setShowreelVideosJson(mediaJsonHelper.toJson(remaining));
        CastingCompany saved = companyRepo.save(company);
        return ResponseEntity.ok(Map.of(
                "message", "Removed from your Movies & Reels profile showcase.",
                "moviesAndReels", remaining,
                "company", authHelper.toSafeCompanyMap(saved)
        ));
    }

    @GetMapping("/projects")
    public ResponseEntity<?> listProjects(@RequestParam(value = "filter", required = false, defaultValue = "ALL") String filter,
                                          HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        List<CastingProject> projects = authHelper.filterProjectsForSession(
                projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId()), session);
        List<Map<String, Object>> filtered = projects.stream()
                .filter(p -> "ALL".equalsIgnoreCase(filter)
                        || ("PROMOTED".equalsIgnoreCase(filter) && p.isPromoted())
                        || ("FACE_REQUEST".equalsIgnoreCase(filter) && (p.getSourceFaceRequestId() != null || "FACE_REQUEST".equalsIgnoreCase(p.getProjectSource())))
                        || ("LEGACY_CC".equalsIgnoreCase(filter) && p.getSourceFaceRequestId() == null)
                        || (p.getStatus() != null && p.getStatus().equalsIgnoreCase(filter))
                        || (p.getWorkflowStatus() != null && p.getWorkflowStatus().equalsIgnoreCase(filter)))
                .map(p -> toProjectSummary(p, company))
                .toList();
        return ResponseEntity.ok(filtered);
    }

    @PostMapping(value = "/projects", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> blockPostProjectJson(HttpSession session) {
        authHelper.requireDashboardCompany(session);
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                "error", "Casting Companies cannot create movie projects. Projects are created automatically when you accept a Production House Face Request."
        ));
    }

    @PostMapping(value = "/projects", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> postProject(
            // 1. Basic project information
            @RequestParam("projectTitle") String projectTitle,
            @RequestParam("projectType") String projectType,
            @RequestParam("productionHouseName") String productionHouseName,
            @RequestParam("castingCompanyName") String castingCompanyName,
            @RequestParam("projectDetails") String projectDetails,
            @RequestParam("projectLanguage") String projectLanguage,
            @RequestParam("projectStage") String projectStage,
            // 2. Talent requirements
            @RequestParam("targetCategory") String targetCategory,
            @RequestParam(value = "targetGender", defaultValue = "Any") String targetGender,
            @RequestParam(value = "ageMin", defaultValue = "18") int ageMin,
            @RequestParam(value = "ageMax", defaultValue = "35") int ageMax,
            @RequestParam(value = "heightRequirement", required = false) String heightRequirement,
            @RequestParam(value = "preferredAppearance", required = false) String preferredAppearance,
            @RequestParam(value = "experienceLevel", defaultValue = "Both") String experienceLevel,
            @RequestParam(value = "artistsRequiredCount", defaultValue = "1") int artistsRequiredCount,
            @RequestParam(value = "roleDescription", required = false) String roleDescription,
            @RequestParam(value = "characterName", required = false) String characterName,
            // 3. Project location and schedule
            @RequestParam(value = "location", required = false) String location,
            @RequestParam(value = "auditionLocation", required = false) String auditionLocation,
            @RequestParam(value = "auditionDate", required = false) String auditionDate,
            @RequestParam(value = "auditionType", defaultValue = "Online") String auditionType,
            @RequestParam(value = "shootingStartDate", required = false) String shootingStartDate,
            @RequestParam(value = "shootingEndDate", required = false) String shootingEndDate,
            @RequestParam(value = "shootingDuration", required = false) String shootingDuration,
            @RequestParam(value = "availabilityRequirements", required = false) String availabilityRequirements,
            @RequestParam(value = "durationType", defaultValue = "Full-Time") String durationType,
            // 4. Payment details
            @RequestParam(value = "paymentType", defaultValue = "Paid") String paymentType,
            @RequestParam(value = "budget", required = false) String budget,
            @RequestParam(value = "paymentBasis", defaultValue = "Per day") String paymentBasis,
            @RequestParam(value = "accommodationProvided", defaultValue = "No") String accommodationProvided,
            @RequestParam(value = "foodProvided", defaultValue = "No") String foodProvided,
            @RequestParam(value = "travelExpensesCovered", defaultValue = "No") String travelExpensesCovered,
            // 5. Audition details
            @RequestParam(value = "auditionProcess", required = false) String auditionProcess,
            @RequestParam(value = "auditionInstructions", required = false) String auditionInstructions,
            @RequestParam(value = "selfIntroVideoRequired", defaultValue = "Yes") String selfIntroVideoRequired,
            @RequestParam(value = "portfolioRequired", defaultValue = "Yes") String portfolioRequired,
            @RequestParam(value = "auditionScript", required = false) String auditionScript,
            @RequestParam(value = "lastDateToApply", required = false) String lastDateToApply,
            @RequestParam(value = "onlineAuditionEnabled", defaultValue = "true") boolean onlineAuditionEnabled,
            // 6. Application requirements
            @RequestParam(value = "requiredPhotographs", required = false) String requiredPhotographs,
            @RequestParam(value = "introVideoRequirement", required = false) String introVideoRequirement,
            @RequestParam(value = "actingPortfolioRequirement", required = false) String actingPortfolioRequirement,
            @RequestParam(value = "previousWorkLinksReq", required = false) String previousWorkLinksReq,
            @RequestParam(value = "applicantContactReq", required = false) String applicantContactReq,
            @RequestParam(value = "additionalDocumentsReq", required = false) String additionalDocumentsReq,
            // 7. Contact information
            @RequestParam(value = "castingDirectorName", required = false) String castingDirectorName,
            @RequestParam(value = "contactEmail", required = false) String contactEmail,
            @RequestParam(value = "contactNumber", required = false) String contactNumber,
            @RequestParam(value = "whatsappNumber", required = false) String whatsappNumber,
            @RequestParam(value = "websiteOrSocialLinks", required = false) String websiteOrSocialLinks,
            // 8. Media and attachments
            @RequestParam(value = "projectPoster", required = false) MultipartFile projectPoster,
            @RequestParam(value = "referenceImages", required = false) MultipartFile[] referenceImages,
            @RequestParam(value = "characterLookReferences", required = false) MultipartFile[] characterLookReferences,
            @RequestParam(value = "auditionScriptPdf", required = false) MultipartFile auditionScriptPdf,
            @RequestParam(value = "projectPromotionalImage", required = false) MultipartFile projectPromotionalImage,
            @RequestParam(value = "tags", required = false) String tags,
            // 9. Movie & Controlled Investment Metadata
            @RequestParam(value = "storyline", required = false) String storyline,
            @RequestParam(value = "genre", required = false) String genre,
            @RequestParam(value = "directorName", required = false) String directorName,
            @RequestParam(value = "producerName", required = false) String producerName,
            @RequestParam(value = "totalEstimatedBudget", required = false) String totalEstimatedBudget,
            @RequestParam(value = "requiresExternalInvestment", required = false) String requiresExternalInvestmentRaw,
            @RequestParam(value = "alreadyRaisedAmount", required = false) String alreadyRaisedAmount,
            @RequestParam(value = "requiredInvestmentAmount", required = false) String requiredInvestmentAmount,
            @RequestParam(value = "investmentPurpose", required = false) String investmentPurpose,
            @RequestParam(value = "fundingDeadline", required = false) String fundingDeadline,
            @RequestParam(value = "investmentProposal", required = false) String investmentProposal,
            @RequestParam(value = "expectedReturns", required = false) String expectedReturns,
            @RequestParam(value = "investmentVisibility", defaultValue = "PUBLIC") String investmentVisibility,
            @RequestParam(value = "submitFundraisingRequest", defaultValue = "false") boolean submitFundraisingRequest,
            @RequestParam(value = "openForInvestment", defaultValue = "false") boolean openForInvestment,
            @RequestParam(value = "fundingGoal", required = false) String fundingGoal,
            @RequestParam(value = "equityOrRevShareTerms", required = false) String equityOrRevShareTerms,
            @RequestParam(value = "productionStage", required = false) String productionStage,
            @RequestParam(value = "expectedTimeline", required = false) String expectedTimeline,
            @RequestParam(value = "logline", required = false) String logline,
            @RequestParam(value = "pitchDeckUrl", required = false) String pitchDeckUrl,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "MANAGE_PROJECTS");
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                "error", "Casting Companies cannot create movie projects. Accept a Production House Face Request to receive a project."
        ));
    }

    @PostMapping("/projects/{id}/promote")
    public ResponseEntity<?> promoteProject(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "MANAGE_PROJECTS");
        authHelper.requireProjectAccess(session, id);
        authHelper.requireTierAtLeast(company, 2, "Project Promotion");
        CastingProject project = projectRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        if (project.isPromoted()) {
            return ResponseEntity.ok(Map.of("message", "Project is already promoted", "project", toProjectSummary(project, company)));
        }
        if (company.getProjectPromotionsRemaining() <= 0) {
            return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED)
                    .body(Map.of("error", "No project promotions remaining on your current pass. Upgrade pass to promote more projects."));
        }
        company.setProjectPromotionsRemaining(company.getProjectPromotionsRemaining() - 1);
        companyRepo.save(company);
        project.setPromoted(true);
        projectRepo.save(project);
        notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                "Project Promoted", "'" + project.getProjectTitle() + "' is now boosted across artist feeds.");
        return ResponseEntity.ok(Map.of("message", "Project promoted!", "project", toProjectSummary(project, company)));
    }

    @PutMapping("/projects/{id}")
    public ResponseEntity<?> updateProject(@PathVariable("id") Long id,
                                           @RequestBody Map<String, Object> body,
                                           HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "MANAGE_PROJECTS");
        authHelper.requireProjectAccess(session, id);
        CastingProject p = projectRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));

        if (p.getSourceFaceRequestId() != null) {
            boolean attemptedMovieEdit = (body.containsKey("projectTitle") && body.get("projectTitle") != null && !String.valueOf(body.get("projectTitle")).trim().equals(p.getProjectTitle()))
                    || (body.containsKey("projectType") && body.get("projectType") != null && !String.valueOf(body.get("projectType")).trim().equals(p.getProjectType()))
                    || (body.containsKey("productionHouseName") && body.get("productionHouseName") != null && !String.valueOf(body.get("productionHouseName")).trim().equals(p.getProductionHouseName()))
                    || (body.containsKey("projectDetails") && body.get("projectDetails") != null && !String.valueOf(body.get("projectDetails")).trim().equals(p.getProjectDetails()))
                    || (body.containsKey("storyline") && body.get("storyline") != null && !String.valueOf(body.get("storyline")).trim().equals(p.getStoryline() == null ? "" : p.getStoryline()))
                    || (body.containsKey("projectLanguage") && body.get("projectLanguage") != null && !String.valueOf(body.get("projectLanguage")).trim().equals(p.getProjectLanguage()));
            if (attemptedMovieEdit) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                        "error", "Production Company movie details are read-only for Casting Companies. You can only update studio casting notes."
                ));
            }
            if (body.containsKey("castingNotes")) {
                p.setCastingNotes(trimOrNull(body.get("castingNotes") == null ? null : String.valueOf(body.get("castingNotes"))));
            }
            if (body.containsKey("auditionLocation")) {
                p.setAuditionLocation(trimOrNull(body.get("auditionLocation") == null ? null : String.valueOf(body.get("auditionLocation"))));
            }
            if (body.containsKey("auditionInstructions")) {
                p.setAuditionInstructions(trimOrNull(body.get("auditionInstructions") == null ? null : String.valueOf(body.get("auditionInstructions"))));
            }
            CastingProject saved = projectRepo.save(p);
            return ResponseEntity.ok(Map.of("message", "Casting notes updated.", "project", toProjectSummary(saved, company)));
        }

        if (body.containsKey("castingNotes")) {
            p.setCastingNotes(trimOrNull(body.get("castingNotes") == null ? null : String.valueOf(body.get("castingNotes"))));
        }

        if (body.containsKey("projectTitle") && !String.valueOf(body.get("projectTitle")).isBlank()) {
            p.setProjectTitle(String.valueOf(body.get("projectTitle")).trim());
        }
        if (body.containsKey("projectType")) p.setProjectType(String.valueOf(body.get("projectType")).trim());
        if (body.containsKey("productionHouseName")) p.setProductionHouseName(trimOrNull(String.valueOf(body.get("productionHouseName"))));
        if (body.containsKey("castingCompanyName")) p.setCastingCompanyName(trimOrNull(String.valueOf(body.get("castingCompanyName"))));
        if (body.containsKey("projectDetails") && !String.valueOf(body.get("projectDetails")).isBlank()) {
            p.setProjectDetails(String.valueOf(body.get("projectDetails")).trim());
        }
        if (body.containsKey("projectLanguage")) p.setProjectLanguage(String.valueOf(body.get("projectLanguage")).trim());
        if (body.containsKey("projectStage")) p.setProjectStage(String.valueOf(body.get("projectStage")).trim());
        if (body.containsKey("targetCategory")) p.setTargetCategory(String.valueOf(body.get("targetCategory")).trim());
        if (body.containsKey("targetGender")) p.setTargetGender(String.valueOf(body.get("targetGender")).trim());
        if (body.containsKey("ageMin") && body.get("ageMin") != null && !String.valueOf(body.get("ageMin")).isBlank()) {
            p.setAgeMin(Integer.parseInt(String.valueOf(body.get("ageMin"))));
        }
        if (body.containsKey("ageMax") && body.get("ageMax") != null && !String.valueOf(body.get("ageMax")).isBlank()) {
            p.setAgeMax(Integer.parseInt(String.valueOf(body.get("ageMax"))));
        }
        if (body.containsKey("artistsRequiredCount") && body.get("artistsRequiredCount") != null && !String.valueOf(body.get("artistsRequiredCount")).isBlank()) {
            p.setArtistsRequiredCount(Math.max(1, Integer.parseInt(String.valueOf(body.get("artistsRequiredCount")))));
        }
        if (body.containsKey("experienceLevel")) p.setExperienceLevel(String.valueOf(body.get("experienceLevel")).trim());
        if (body.containsKey("roleDescription")) p.setRoleDescription(trimOrNull(String.valueOf(body.get("roleDescription"))));
        if (body.containsKey("characterName")) p.setCharacterName(trimOrNull(String.valueOf(body.get("characterName"))));
        if (body.containsKey("location")) p.setLocation(trimOrNull(String.valueOf(body.get("location"))));
        if (body.containsKey("auditionLocation")) p.setAuditionLocation(trimOrNull(String.valueOf(body.get("auditionLocation"))));
        if (body.containsKey("auditionType")) p.setAuditionType(String.valueOf(body.get("auditionType")).trim());
        if (body.containsKey("auditionDate")) p.setAuditionDate(parseDateOrNull(String.valueOf(body.get("auditionDate"))));
        if (body.containsKey("shootingStartDate")) p.setShootingStartDate(parseDateOrNull(String.valueOf(body.get("shootingStartDate"))));
        if (body.containsKey("shootingEndDate")) p.setShootingEndDate(parseDateOrNull(String.valueOf(body.get("shootingEndDate"))));
        if (body.containsKey("lastDateToApply")) {
            LocalDate deadline = parseDateOrNull(String.valueOf(body.get("lastDateToApply")));
            p.setLastDateToApply(deadline);
            if (deadline != null) p.setExpiryDate(deadline);
        }
        if (body.containsKey("budget")) p.setBudget(trimOrNull(String.valueOf(body.get("budget"))));
        if (body.containsKey("paymentType")) p.setPaymentType(String.valueOf(body.get("paymentType")).trim());
        if (body.containsKey("paymentBasis")) p.setPaymentBasis(String.valueOf(body.get("paymentBasis")).trim());
        if (body.containsKey("auditionInstructions")) p.setAuditionInstructions(trimOrNull(String.valueOf(body.get("auditionInstructions"))));
        if (body.containsKey("status")) p.setStatus(String.valueOf(body.get("status")).trim().toUpperCase(Locale.ROOT));
        if (body.containsKey("tags")) p.setTags(trimOrNull(String.valueOf(body.get("tags"))));
        if (body.containsKey("storyline")) p.setStoryline(trimOrNull(body.get("storyline") == null ? null : String.valueOf(body.get("storyline"))));
        if (body.containsKey("genre")) p.setGenre(trimOrNull(body.get("genre") == null ? null : String.valueOf(body.get("genre"))));
        if (body.containsKey("directorName")) p.setDirectorName(trimOrNull(body.get("directorName") == null ? null : String.valueOf(body.get("directorName"))));
        if (body.containsKey("producerName")) p.setProducerName(trimOrNull(body.get("producerName") == null ? null : String.valueOf(body.get("producerName"))));
        if (body.containsKey("totalEstimatedBudget")) p.setTotalEstimatedBudget(parseBigDecimalOrNull(body.get("totalEstimatedBudget") == null ? null : String.valueOf(body.get("totalEstimatedBudget"))));
        if (body.containsKey("requiresExternalInvestment")) {
            boolean reqInv = Boolean.TRUE.equals(body.get("requiresExternalInvestment"))
                    || "true".equalsIgnoreCase(String.valueOf(body.get("requiresExternalInvestment")))
                    || "yes".equalsIgnoreCase(String.valueOf(body.get("requiresExternalInvestment")));
            p.setRequiresExternalInvestment(reqInv);
            if (!reqInv) {
                p.setOpenForInvestment(false);
                p.setFundraisingApprovalStatus("NOT_REQUIRED");
            } else if ("NOT_REQUIRED".equalsIgnoreCase(p.getFundraisingApprovalStatus())) {
                p.setOpenForInvestment(false);
                p.setFundraisingApprovalStatus("DRAFT");
            }
        }
        if (body.containsKey("alreadyRaisedAmount")) p.setAlreadyRaisedAmount(parseBigDecimalOrNull(body.get("alreadyRaisedAmount") == null ? null : String.valueOf(body.get("alreadyRaisedAmount"))));
        if (body.containsKey("requiredInvestmentAmount")) {
            BigDecimal reqAmt = parseBigDecimalOrNull(body.get("requiredInvestmentAmount") == null ? null : String.valueOf(body.get("requiredInvestmentAmount")));
            p.setRequiredInvestmentAmount(reqAmt);
            if (reqAmt != null) p.setFundingGoal(reqAmt);
        }
        if (body.containsKey("investmentPurpose")) p.setInvestmentPurpose(trimOrNull(body.get("investmentPurpose") == null ? null : String.valueOf(body.get("investmentPurpose"))));
        if (body.containsKey("fundingDeadline")) p.setFundingDeadline(parseDateOrNull(body.get("fundingDeadline") == null ? null : String.valueOf(body.get("fundingDeadline"))));
        if (body.containsKey("investmentProposal")) p.setInvestmentProposal(trimOrNull(body.get("investmentProposal") == null ? null : String.valueOf(body.get("investmentProposal"))));
        if (body.containsKey("expectedReturns")) p.setExpectedReturns(trimOrNull(body.get("expectedReturns") == null ? null : String.valueOf(body.get("expectedReturns"))));
        if (body.containsKey("investmentVisibility")) p.setInvestmentVisibility(trimOrNull(body.get("investmentVisibility") == null ? null : String.valueOf(body.get("investmentVisibility"))));

        // Only allow openForInvestment=true if Admin already approved fundraising
        if (body.containsKey("openForInvestment")) {
            boolean wantOpen = Boolean.TRUE.equals(body.get("openForInvestment"))
                    || "true".equalsIgnoreCase(String.valueOf(body.get("openForInvestment")));
            p.setOpenForInvestment(wantOpen && "APPROVED".equalsIgnoreCase(p.getFundraisingApprovalStatus()));
        }
        if (body.containsKey("fundingGoal")) p.setFundingGoal(parseBigDecimalOrNull(body.get("fundingGoal") == null ? null : String.valueOf(body.get("fundingGoal"))));
        if (body.containsKey("equityOrRevShareTerms")) p.setEquityOrRevShareTerms(trimOrNull(body.get("equityOrRevShareTerms") == null ? null : String.valueOf(body.get("equityOrRevShareTerms"))));
        if (body.containsKey("productionStage")) p.setProductionStage(trimOrNull(body.get("productionStage") == null ? null : String.valueOf(body.get("productionStage"))));
        if (body.containsKey("expectedTimeline")) p.setExpectedTimeline(trimOrNull(body.get("expectedTimeline") == null ? null : String.valueOf(body.get("expectedTimeline"))));
        if (body.containsKey("logline")) p.setLogline(trimOrNull(body.get("logline") == null ? null : String.valueOf(body.get("logline"))));
        if (body.containsKey("pitchDeckUrl")) p.setPitchDeckUrl(trimOrNull(body.get("pitchDeckUrl") == null ? null : String.valueOf(body.get("pitchDeckUrl"))));

        CastingProject saved = projectRepo.save(p);
        notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                "Project Updated", "'" + saved.getProjectTitle() + "' details were updated.");
        return ResponseEntity.ok(Map.of("message", "Project updated successfully.", "project", toProjectSummary(saved, company)));
    }

    @PatchMapping("/projects/{id}/casting-notes")
    public ResponseEntity<?> updateCastingNotes(@PathVariable("id") Long id,
                                                @RequestBody Map<String, String> body,
                                                HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        authHelper.requireTeamPermission(session, "MANAGE_PROJECTS", "SHORTLIST_ARTISTS", "VIEW_APPLICATIONS");
        authHelper.requireProjectAccess(session, id);
        CastingProject p = projectRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        p.setCastingNotes(trimOrNull(body != null ? body.get("castingNotes") : null));
        CastingProject saved = projectRepo.save(p);
        return ResponseEntity.ok(Map.of("message", "Casting notes saved.", "project", toProjectSummary(saved, company)));
    }

    @PatchMapping("/projects/{id}/status")
    public ResponseEntity<?> updateProjectStatus(@PathVariable("id") Long id,
                                                 @RequestBody Map<String, String> body,
                                                 HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "MANAGE_PROJECTS");
        authHelper.requireProjectAccess(session, id);
        CastingProject p = projectRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        String nextStatus = body.getOrDefault("status", "ACTIVE").trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ACTIVE", "PAUSED", "CLOSED", "COMPLETED").contains(nextStatus)) {
            return ResponseEntity.badRequest().body(Map.of("error", "Status must be ACTIVE, PAUSED, CLOSED, or COMPLETED."));
        }
        p.setStatus(nextStatus);
        if ("CLOSED".equals(nextStatus)) {
            p.setProjectStage("Closed");
        } else if ("COMPLETED".equals(nextStatus)) {
            p.setProjectStage("Completed");
        } else if ("ACTIVE".equals(nextStatus)
                && ("Closed".equalsIgnoreCase(p.getProjectStage()) || "Completed".equalsIgnoreCase(p.getProjectStage()))) {
            p.setProjectStage("Casting Open");
        }
        CastingProject saved = projectRepo.save(p);
        notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                "Casting Status Changed", "'" + saved.getProjectTitle() + "' is now " + nextStatus + ".");
        return ResponseEntity.ok(Map.of("message", "Project status changed to " + nextStatus, "project", toProjectSummary(saved, company)));
    }

    @DeleteMapping("/projects/{id}")
    @Transactional
    public ResponseEntity<?> deleteProject(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "MANAGE_PROJECTS");
        authHelper.requireProjectAccess(session, id);
        CastingProject p = projectRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        String title = p.getProjectTitle();
        appRepo.deleteByProjectId(id);
        auditionRepo.deleteByProjectIdAndCompanyId(id, company.getId());
        projectRepo.delete(p);
        notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                "Project Deleted", "'" + title + "' and its applications were removed.");
        return ResponseEntity.ok(Map.of("message", "Project deleted successfully."));
    }

    @GetMapping("/applications")
    public ResponseEntity<?> viewApplications(
            @RequestParam(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "actingRequirementId", required = false) Long actingRequirementId,
            @RequestParam(value = "tab", required = false, defaultValue = "ALL") String tab,
            @RequestParam(value = "role", required = false, defaultValue = "ALL") String role,
            @RequestParam(value = "professionalType", required = false, defaultValue = "ALL") String professionalType,
            @RequestParam(value = "q", required = false, defaultValue = "") String q,
            @RequestParam(value = "ageMin", required = false) Integer ageMin,
            @RequestParam(value = "ageMax", required = false) Integer ageMax,
            @RequestParam(value = "language", required = false, defaultValue = "") String language,
            @RequestParam(value = "location", required = false, defaultValue = "") String location,
            @RequestParam(value = "experience", required = false, defaultValue = "") String experience,
            @RequestParam(value = "sort", required = false, defaultValue = "RELEVANCE") String sort,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        authHelper.requireTeamPermission(session, "VIEW_APPLICATIONS", "SHORTLIST_ARTISTS", "SCHEDULE_AUDITIONS");
        if (projectId != null) {
            authHelper.requireProjectAccess(session, projectId);
        }
        List<CastingProject> projects = authHelper.filterProjectsForSession(
                projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId()), session);
        if (projects.isEmpty()) {
            return ResponseEntity.ok(Map.of("projects", List.of(), "applications", List.of(), "roles", List.of(), "statusCounts", Map.of()));
        }
        CastingProject activeProject = null;
        if (projectId != null) {
            activeProject = projectRepo.findByIdAndCompanyId(projectId, company.getId()).orElse(null);
            if (activeProject != null) {
                activeProject.setLastViewedDate(LocalDate.now());
                projectRepo.save(activeProject);
            }
        }
        Map<Long, String> projectTitleById = projects.stream()
                .collect(Collectors.toMap(CastingProject::getId, p -> p.getProjectTitle() != null ? p.getProjectTitle() : "Project #" + p.getId(), (a, b) -> a));

        Map<Long, ArtistProfile> artistById = artistRepo.findAll().stream()
                .collect(Collectors.toMap(ArtistProfile::getId, a -> a));
        Map<String, UserRole> roleByEmail = profTypeHelper.loadRoleByEmail();
        Set<Long> unlockedIds = getUnlockedContactIds(company.getId());
        Set<Long> savedIds = getSavedArtistIds(company.getId());

        List<ProjectApplication> allProjectApps;
        if (activeProject != null) {
            allProjectApps = appRepo.findByProjectIdOrderByAppliedAtDesc(activeProject.getId());
        } else {
            List<Long> allProjectIds = projects.stream().map(CastingProject::getId).toList();
            allProjectApps = allProjectIds.isEmpty() ? List.of() : appRepo.findByProjectIdInOrderByAppliedAtDesc(allProjectIds);
        }
        // Build set of artists who were invited / sent a request by this CC (exclude them from Requests Received)
        Set<String> invitedArtistsInProject = new HashSet<>();
        if (frInviteRepo != null) {
            for (CastingProject p : projects) {
                if (p.getSourceFaceRequestId() != null) {
                    frInviteRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(p.getSourceFaceRequestId())
                            .forEach(inv -> {
                                if (inv.getArtist() != null && inv.getArtist().getId() != null) {
                                    invitedArtistsInProject.add(p.getId() + "|" + inv.getArtist().getId());
                                }
                            });
                }
            }
        }
        Set<String> lockedAppStatuses = Set.of("SELECTED", "OFFER_SENT", "OFFER_ACCEPTED", "CONTRACT_SIGNED", "CONFIRMED");
        Set<String> lockedArtistsInProject = allProjectApps.stream()
                .filter(pa -> pa.getStatus() != null && lockedAppStatuses.contains(pa.getStatus().trim().toUpperCase(Locale.ROOT)))
                .map(pa -> pa.getProjectId() + "|" + pa.getArtistId())
                .collect(Collectors.toSet());
        List<ProjectApplication> rawApps = allProjectApps.stream()
                .filter(pa -> {
                    String st = pa.getStatus() == null ? "" : pa.getStatus().trim().toUpperCase(Locale.ROOT);
                    // Exclude CC-sent requests / invited candidates — show only organic/random applications from professionals
                    if ("INVITED".equals(st) || "AUDITION_INVITED".equals(st)) {
                        return false;
                    }
                    if (invitedArtistsInProject.contains(pa.getProjectId() + "|" + pa.getArtistId())) {
                        return false;
                    }
                    return !(pa.getActingRequirementId() == null
                            && lockedArtistsInProject.contains(pa.getProjectId() + "|" + pa.getArtistId())
                            && !lockedAppStatuses.contains(st)
                            && !"REJECTED".equals(st));
                })
                .toList();
        List<String> roles = rawApps.stream().map(ProjectApplication::getRoleName).filter(Objects::nonNull).distinct().toList();
        String query = q.trim().toLowerCase(Locale.ROOT);
        String langF = language.trim().toLowerCase(Locale.ROOT);
        String locF = location.trim().toLowerCase(Locale.ROOT);
        String expF = experience.trim().toLowerCase(Locale.ROOT);

        Map<String, Long> statusCounts = new LinkedHashMap<>();
        statusCounts.put("ALL", (long) rawApps.size());
        statusCounts.put("APPLIED", rawApps.stream().filter(pa -> "APPLIED".equalsIgnoreCase(pa.getStatus()) || "SUBMITTED".equalsIgnoreCase(pa.getStatus())).count());
        statusCounts.put("UNDER_REVIEW", rawApps.stream().filter(pa -> "UNDER_REVIEW".equalsIgnoreCase(pa.getStatus())).count());
        statusCounts.put("SHORTLISTED", rawApps.stream().filter(pa -> "SHORTLISTED".equalsIgnoreCase(pa.getStatus())).count());
        statusCounts.put("INVITED", rawApps.stream().filter(pa -> "INVITED".equalsIgnoreCase(pa.getStatus()) || "AUDITION_INVITED".equalsIgnoreCase(pa.getStatus())).count());
        statusCounts.put("AUDITION_COMPLETED", rawApps.stream().filter(pa -> "AUDITION_COMPLETED".equalsIgnoreCase(pa.getStatus())).count());
        statusCounts.put("SUGGESTED", rawApps.stream().filter(pa -> "SUGGESTED".equalsIgnoreCase(pa.getStatus())).count());
        statusCounts.put("SELECTED", rawApps.stream().filter(pa -> "SELECTED".equalsIgnoreCase(pa.getStatus())).count());
        statusCounts.put("OFFER_SENT", rawApps.stream().filter(pa -> "OFFER_SENT".equalsIgnoreCase(pa.getStatus()) || "OFFER_ACCEPTED".equalsIgnoreCase(pa.getStatus())).count());
        statusCounts.put("CONTRACT_SIGNED", rawApps.stream().filter(pa -> "CONTRACT_SIGNED".equalsIgnoreCase(pa.getStatus())).count());
        statusCounts.put("CONFIRMED", rawApps.stream().filter(pa -> "CONFIRMED".equalsIgnoreCase(pa.getStatus())).count());
        statusCounts.put("REJECTED", rawApps.stream().filter(pa -> "REJECTED".equalsIgnoreCase(pa.getStatus())).count());
        statusCounts.put("BACKUPS", rawApps.stream().filter(ProjectApplication::isBackupCandidate).count());

        List<Map<String, Object>> items = rawApps.stream()
                .filter(pa -> actingRequirementId == null || actingRequirementId.equals(pa.getActingRequirementId()))
                .filter(pa -> "ALL".equalsIgnoreCase(tab)
                        || ("BACKUPS".equalsIgnoreCase(tab) && pa.isBackupCandidate())
                        || ("INVITED".equalsIgnoreCase(tab) && ("INVITED".equalsIgnoreCase(pa.getStatus()) || "AUDITION_INVITED".equalsIgnoreCase(pa.getStatus())))
                        || ("APPLIED".equalsIgnoreCase(tab) && ("APPLIED".equalsIgnoreCase(pa.getStatus()) || "SUBMITTED".equalsIgnoreCase(pa.getStatus())))
                        || (pa.getStatus() != null && pa.getStatus().equalsIgnoreCase(tab)))
                .filter(pa -> "ALL".equalsIgnoreCase(role) || (pa.getRoleName() != null && pa.getRoleName().equalsIgnoreCase(role)))
                .map(pa -> {
                    ArtistProfile a = artistById.get(pa.getArtistId());
                    if (a == null) return null;
                    if (!profTypeHelper.matchesFilter(a, roleByEmail, professionalType)) return null;
                    if (!query.isEmpty()
                            && !(a.getFullName() != null && a.getFullName().toLowerCase(Locale.ROOT).contains(query))
                            && !(a.getCity() != null && a.getCity().toLowerCase(Locale.ROOT).contains(query))
                            && !(a.getCategory() != null && a.getCategory().toLowerCase(Locale.ROOT).contains(query))
                            && !(a.getLanguages() != null && a.getLanguages().toLowerCase(Locale.ROOT).contains(query))
                            && !(a.getExpertise() != null && a.getExpertise().toLowerCase(Locale.ROOT).contains(query))
                            && !(a.getSkills() != null && a.getSkills().toLowerCase(Locale.ROOT).contains(query))) {
                        return null;
                    }
                    if (ageMin != null && a.getAge() < ageMin) return null;
                    if (ageMax != null && a.getAge() > ageMax) return null;
                    if (!langF.isEmpty() && (a.getLanguages() == null || !a.getLanguages().toLowerCase(Locale.ROOT).contains(langF))) return null;
                    if (!locF.isEmpty() && (a.getCity() == null || !a.getCity().toLowerCase(Locale.ROOT).contains(locF))) return null;
                    if (!expF.isEmpty() && !"all".equals(expF)
                            && (a.getExpertise() == null || !a.getExpertise().toLowerCase(Locale.ROOT).contains(expF))) return null;

                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("applicationId", pa.getId());
                    m.put("projectId", pa.getProjectId());
                    m.put("actingRequirementId", pa.getActingRequirementId());
                    m.put("roleName", pa.getRoleName());
                    m.put("assignedRole", pa.getAssignedRole());
                    m.put("applicationStatus", pa.getStatus());
                    m.put("rating", pa.getRating());
                    m.put("internalComment", pa.getInternalComment());
                    m.put("coverMessage", activePass ? pa.getCoverMessage() : "Take a subscription pass to view application details.");
                    m.put("portfolioUrl", activePass ? pa.getPortfolioUrl() : null);
                    m.put("additionalPhotos", activePass ? mediaJsonHelper.parsePhotos(pa.getAdditionalPhotoPathsJson()) : List.of());
                    m.put("backupCandidate", pa.isBackupCandidate());
                    m.put("updatedAt", pa.getUpdatedAt());
                    m.put("auditionSubmissionTitle", activePass ? pa.getAuditionSubmissionTitle() : null);
                    m.put("auditionVideoUrl", activePass ? pa.getAuditionVideoUrl() : null);
                    m.put("requiresPass", !activePass);
                    m.put("projectTitle", projectTitleById.getOrDefault(pa.getProjectId(), "Project #" + pa.getProjectId()));
                    m.put("appliedAt", pa.getAppliedAt());
                    m.put("artist", toArtistView(a, unlockedIds.contains(a.getId()), savedIds.contains(a.getId()), roleByEmail, activePass));
                    return m;
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(ArrayList::new));

        if ("POPULAR".equalsIgnoreCase(sort)) {
            items.sort((x, y) -> Integer.compare(
                    (int) ((Map<?, ?>) y.get("artist")).get("viewsCount"),
                    (int) ((Map<?, ?>) x.get("artist")).get("viewsCount")));
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("projects", projects.stream().map(p -> toProjectSummary(p, company)).toList());
        resp.put("activeProject", activeProject != null ? toProjectSummary(activeProject, company) : null);
        resp.put("roles", roles);
        resp.put("statusCounts", statusCounts);
        resp.put("applications", items);
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/applications/{id}/status")
    public ResponseEntity<?> updateApplicationStatus(@PathVariable("id") Long id,
                                                   @RequestBody Map<String, String> body,
                                                   HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        ProjectApplication pa = appRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Application not found"));
        CastingProject project = projectRepo.findByIdAndCompanyId(pa.getProjectId(), company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Unauthorized project access"));
        authHelper.requireProjectAccess(session, project.getId());
        authHelper.requireTeamPermission(session, "SHORTLIST_ARTISTS", "VIEW_APPLICATIONS");
        String prevStatus = pa.getStatus() == null ? "" : pa.getStatus().trim().toUpperCase(Locale.ROOT);
        String status = body.getOrDefault("status", "SHORTLISTED").toUpperCase(Locale.ROOT);
        boolean allowUnlock = "true".equalsIgnoreCase(body.getOrDefault("allowUnlock", "false"));
        Set<String> lockedStatuses = Set.of("SELECTED", "OFFER_SENT", "OFFER_ACCEPTED", "CONTRACT_SIGNED", "CONFIRMED");
        Set<String> preLockStatuses = Set.of("APPLIED", "SUBMITTED", "UNDER_REVIEW", "SHORTLISTED",
                "INVITED", "AUDITION_INVITED", "AUDITION_COMPLETED", "SUGGESTED", "RESCHEDULED");
        if (lockedStatuses.contains(prevStatus) && preLockStatuses.contains(status) && !allowUnlock) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "error", "Candidate is already Cast / Locked (" + prevStatus + "). Unlock explicitly before moving back to Shortlisted."
            ));
        }
        pa.setStatus(status);
        pa.setUpdatedAt(LocalDateTime.now());
        ProjectApplication saved = appRepo.save(pa);

        artistRepo.findById(saved.getArtistId()).ifPresent(artist ->
                notificationService.notifyActor(artist,
                        "Application Update: " + project.getProjectTitle(),
                        company.getCompanyName() + " updated your application for '" + saved.getRoleName() + "' to " + status + ".",
                        "CASTING_APP_" + status,
                        saved.getId()));
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/applications/{id}")
    public ResponseEntity<?> deleteApplication(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        ProjectApplication pa = appRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Application not found"));
        CastingProject project = projectRepo.findByIdAndCompanyId(pa.getProjectId(), company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Unauthorized project access"));
        authHelper.requireProjectAccess(session, project.getId());
        authHelper.requireTeamPermission(session, "SHORTLIST_ARTISTS", "VIEW_APPLICATIONS");
        appRepo.delete(pa);
        return ResponseEntity.ok(Map.of("deleted", true, "id", id));
    }

    @PostMapping("/applications/{id}/review")
    public ResponseEntity<?> reviewApplication(@PathVariable("id") Long id,
                                               @RequestBody Map<String, Object> body,
                                               HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        ProjectApplication pa = appRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Application not found"));
        CastingProject project = projectRepo.findByIdAndCompanyId(pa.getProjectId(), company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Unauthorized project access"));
        authHelper.requireProjectAccess(session, project.getId());
        authHelper.requireTeamPermission(session, "SHORTLIST_ARTISTS", "VIEW_APPLICATIONS");

        String prevStatus = pa.getStatus();
        String prevStatusUpper = prevStatus == null ? "" : prevStatus.trim().toUpperCase(Locale.ROOT);
        boolean allowUnlock = Boolean.parseBoolean(String.valueOf(body.getOrDefault("allowUnlock", false)));
        Set<String> lockedStatuses = Set.of("SELECTED", "OFFER_SENT", "OFFER_ACCEPTED", "CONTRACT_SIGNED", "CONFIRMED");
        Set<String> preLockStatuses = Set.of("APPLIED", "SUBMITTED", "UNDER_REVIEW", "SHORTLISTED",
                "INVITED", "AUDITION_INVITED", "AUDITION_COMPLETED", "SUGGESTED", "RESCHEDULED");
        if (body.containsKey("status") && body.get("status") != null && !String.valueOf(body.get("status")).isBlank()) {
            String st = String.valueOf(body.get("status")).trim().toUpperCase(Locale.ROOT);
            if (!Set.of("APPLIED", "SUBMITTED", "UNDER_REVIEW", "SHORTLISTED", "INVITED", "AUDITION_INVITED",
                    "AUDITION_COMPLETED", "SUGGESTED", "SELECTED", "REJECTED",
                    "OFFER_SENT", "OFFER_ACCEPTED", "OFFER_DECLINED", "CONTRACT_SIGNED",
                    "CONFIRMED", "WITHDRAWN", "CANCELLED", "RESCHEDULED").contains(st)) {
                return ResponseEntity.badRequest().body(Map.of("error", "Unsupported application status: " + st));
            }
            if (lockedStatuses.contains(prevStatusUpper) && preLockStatuses.contains(st) && !allowUnlock) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                        "error", "Candidate is already Cast / Locked (" + prevStatusUpper + "). Unlock explicitly before moving back to Shortlisted."
                ));
            }
            pa.setStatus(st);
        }
        if (body.containsKey("rating") && body.get("rating") != null && !String.valueOf(body.get("rating")).isBlank()) {
            int rating = Integer.parseInt(String.valueOf(body.get("rating")));
            pa.setRating(Math.max(1, Math.min(5, rating)));
        }
        if (body.containsKey("internalComment")) {
            Object rawComment = body.get("internalComment");
            pa.setInternalComment(rawComment == null ? null : trimOrNull(String.valueOf(rawComment)));
        }
        if (body.containsKey("assignedRole")) {
            Object rawRole = body.get("assignedRole");
            pa.setAssignedRole(rawRole == null ? null : trimOrNull(String.valueOf(rawRole)));
        }
        if (body.containsKey("backupCandidate") && body.get("backupCandidate") != null) {
            pa.setBackupCandidate(Boolean.parseBoolean(String.valueOf(body.get("backupCandidate"))));
        }
        pa.setUpdatedAt(LocalDateTime.now());
        ProjectApplication saved = appRepo.save(pa);

        ArtistProfile artist = artistRepo.findById(saved.getArtistId()).orElse(null);
        if (artist != null) {
            if ("SELECTED".equalsIgnoreCase(saved.getStatus()) || "REJECTED".equalsIgnoreCase(saved.getStatus())) {
                notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                        "Application " + saved.getStatus(),
                        artist.getFullName() + " marked " + saved.getStatus() + " for '" + project.getProjectTitle() + "'.");
            }
            if (saved.getStatus() != null && !saved.getStatus().equalsIgnoreCase(prevStatus)) {
                notificationService.notifyActor(artist,
                        "Application " + saved.getStatus().replace('_', ' ') + ": " + project.getProjectTitle(),
                        company.getCompanyName() + " updated your application for '" + saved.getRoleName() + "' to " + saved.getStatus() + ".",
                        "CASTING_APP_" + saved.getStatus(),
                        saved.getId());
            }
        }

        return ResponseEntity.ok(Map.of("application", saved, "message", "Application review saved."));
    }

    @PostMapping("/artists/search")
    public ResponseEntity<?> searchArtists(@RequestBody Map<String, Object> filters, HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);

        String sortBy = String.valueOf(filters.getOrDefault("sortBy", "Relevant"));
        String professionalType = String.valueOf(filters.getOrDefault("professionalType", "All")).trim();
        String category = String.valueOf(filters.getOrDefault("category", "All"));
        String gender = String.valueOf(filters.getOrDefault("gender", "All"));
        String agency = String.valueOf(filters.getOrDefault("agency", "All"));
        int ageMin = Integer.parseInt(String.valueOf(filters.getOrDefault("ageMin", 0)));
        int ageMax = Integer.parseInt(String.valueOf(filters.getOrDefault("ageMax", 75)));
        String city = String.valueOf(filters.getOrDefault("city", "")).trim();
        String expertise = String.valueOf(filters.getOrDefault("expertise", "All"));
        String language = String.valueOf(filters.getOrDefault("language", "")).trim();
        String skills = String.valueOf(filters.getOrDefault("skills", "")).trim();
        String keyword = String.valueOf(filters.getOrDefault("keyword", "")).trim();
        boolean videoOnly = Boolean.parseBoolean(String.valueOf(filters.getOrDefault("videoOnly", false)));
        boolean verifiedOnly = Boolean.parseBoolean(String.valueOf(filters.getOrDefault("verifiedOnly", false)));
        boolean recordHistory = Boolean.parseBoolean(String.valueOf(filters.getOrDefault("recordHistory", true)));

        if (recordHistory && (!"All".equalsIgnoreCase(category) || !city.isBlank() || !keyword.isBlank() || !skills.isBlank())) {
            SearchHistoryEntry she = new SearchHistoryEntry();
            she.setCompanyId(company.getId());
            she.setCategory("All".equalsIgnoreCase(category) ? null : category);
            she.setCity(city.isBlank() ? null : city);
            she.setKeyword(!keyword.isBlank() ? keyword : (skills.isBlank() ? null : skills));
            searchHistoryRepo.save(she);
        }

        Set<Long> unlockedIds = getUnlockedContactIds(company.getId());
        Set<Long> savedIds = getSavedArtistIds(company.getId());
        Map<String, UserRole> roleByEmail = profTypeHelper.loadRoleByEmail();
        String cityLc = city.toLowerCase(Locale.ROOT);
        String langLc = language.toLowerCase(Locale.ROOT);
        String skillsLc = skills.toLowerCase(Locale.ROOT);
        String kwLc = keyword.toLowerCase(Locale.ROOT);

        List<ArtistProfile> matched = artistRepo.findAll().stream()
                .filter(this::isPublicProfileVisible)
                .filter(a -> profTypeHelper.matchesFilter(a, roleByEmail, professionalType))
                .filter(a -> "All".equalsIgnoreCase(category)
                        || (a.getCategory() != null && a.getCategory().equalsIgnoreCase(category))
                        || (a.getSecondaryRoles() != null && a.getSecondaryRoles().toLowerCase(Locale.ROOT).contains(category.toLowerCase(Locale.ROOT))))
                .filter(a -> "All".equalsIgnoreCase(gender) || (a.getGender() != null && a.getGender().equalsIgnoreCase(gender)))
                .filter(a -> "All".equalsIgnoreCase(agency) || (a.getAgencyName() != null && a.getAgencyName().equalsIgnoreCase(agency)))
                .filter(a -> a.getAge() >= ageMin && a.getAge() <= ageMax)
                .filter(a -> cityLc.isEmpty() || "any".equals(cityLc) || (a.getCity() != null && a.getCity().toLowerCase(Locale.ROOT).contains(cityLc)))
                .filter(a -> "All".equalsIgnoreCase(expertise)
                        || (a.getExpertise() != null && a.getExpertise().toLowerCase(Locale.ROOT).contains(expertise.toLowerCase(Locale.ROOT))))
                .filter(a -> langLc.isEmpty() || (a.getLanguages() != null && a.getLanguages().toLowerCase(Locale.ROOT).contains(langLc)))
                .filter(a -> skillsLc.isEmpty()
                        || (a.getSkills() != null && a.getSkills().toLowerCase(Locale.ROOT).contains(skillsLc))
                        || (a.getKeywords() != null && a.getKeywords().toLowerCase(Locale.ROOT).contains(skillsLc)))
                .filter(a -> !videoOnly || a.isHasVideo())
                .filter(a -> !verifiedOnly || a.isProfileVerified())
                .filter(a -> kwLc.isEmpty()
                        || (a.getFullName() != null && a.getFullName().toLowerCase(Locale.ROOT).contains(kwLc))
                        || (a.getSkills() != null && a.getSkills().toLowerCase(Locale.ROOT).contains(kwLc))
                        || (a.getKeywords() != null && a.getKeywords().toLowerCase(Locale.ROOT).contains(kwLc))
                        || (a.getBio() != null && a.getBio().toLowerCase(Locale.ROOT).contains(kwLc)))
                .collect(Collectors.toCollection(ArrayList::new));

        if ("Most Viewed".equalsIgnoreCase(sortBy)) {
            matched.sort(Comparator.comparingInt(ArtistProfile::getViewsCount).reversed());
        } else if ("Newest".equalsIgnoreCase(sortBy)) {
            matched.sort(Comparator.comparingLong(ArtistProfile::getId).reversed());
        } else {
            matched.sort(Comparator.comparing(ArtistProfile::isShowcaseBadge).reversed()
                    .thenComparingInt(ArtistProfile::getViewsCount).reversed());
        }

        return ResponseEntity.ok(Map.of(
                "total", matched.size(),
                "hasActivePass", activePass,
                "artists", matched.stream()
                        .map(a -> toArtistView(a, unlockedIds.contains(a.getId()), savedIds.contains(a.getId()), roleByEmail, activePass))
                        .toList()
        ));
    }

    @PostMapping("/artists/{artistId}/verify")
    public ResponseEntity<?> verifyArtistProfile(@PathVariable("artistId") Long artistId,
                                                 @RequestBody Map<String, String> body,
                                                 HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "VERIFY_ACTORS");
        ArtistProfile artist = artistRepo.findById(artistId)
                .orElseThrow(() -> new IllegalArgumentException("Artist not found"));

        String status = body.getOrDefault("status", "Verified").trim();
        if (!Set.of("Verified", "Rejected", "Pending").contains(status)) {
            status = "Verified".equalsIgnoreCase(status) ? "Verified"
                    : ("Rejected".equalsIgnoreCase(status) ? "Rejected" : "Pending");
        }
        artist.setVerificationStatus(status);
        artist.setProfileVerified("Verified".equals(status));
        if (body.containsKey("notes")) {
            artist.setVerificationNotes(trimOrNull(body.get("notes")));
        }
        ArtistProfile saved = artistRepo.save(artist);
        notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                "Actor Verification Updated",
                saved.getFullName() + " profile marked as " + saved.getVerificationStatus() + ".");

        boolean unlocked = getUnlockedContactIds(company.getId()).contains(saved.getId());
        boolean savedFlag = getSavedArtistIds(company.getId()).contains(saved.getId());
        return ResponseEntity.ok(Map.of(
                "artist", toArtistView(saved, unlocked, savedFlag),
                "message", saved.getFullName() + " verification set to " + saved.getVerificationStatus()
        ));
    }

    @GetMapping("/artists/{artistId}/portfolio-download")
    public ResponseEntity<byte[]> downloadArtistPortfolio(@PathVariable("artistId") Long artistId, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        ArtistProfile artist = artistRepo.findById(artistId)
                .orElseThrow(() -> new IllegalArgumentException("Artist not found"));
        boolean unlocked = getUnlockedContactIds(company.getId()).contains(artistId);

        List<SimplePdfExportService.PdfSection> sections = List.of(
                new SimplePdfExportService.PdfSection("Artist Profile", List.of(
                        "Name: " + artist.getFullName(),
                        "Category: " + artist.getCategory() + (artist.getSecondaryRoles() != null ? " / " + artist.getSecondaryRoles() : ""),
                        "Age / Gender: " + artist.getAge() + " yrs / " + artist.getGender(),
                        "Location: " + artist.getCity(),
                        "Experience: " + artist.getExpertise(),
                        "Agency: " + artist.getAgencyName(),
                        "Verification: " + artist.getVerificationStatus()
                )),
                new SimplePdfExportService.PdfSection("Skills & Bio", List.of(
                        "Languages: " + (artist.getLanguages() != null ? artist.getLanguages() : "N/A"),
                        "Skills: " + (artist.getSkills() != null ? artist.getSkills() : "N/A"),
                        "Bio: " + (artist.getBio() != null ? artist.getBio() : "N/A"),
                        "Portfolio URL: " + (artist.getPortfolioUrl() != null ? artist.getPortfolioUrl() : "N/A"),
                        "Showreel Video: " + (artist.getVideoUrl() != null ? artist.getVideoUrl() : "N/A")
                )),
                new SimplePdfExportService.PdfSection("Contact Details", List.of(
                        "Email: " + (unlocked ? artist.getEmail() : maskEmail(artist.getEmail())),
                        "Phone: " + (unlocked ? artist.getPhone() : maskPhone(artist.getPhone())),
                        "Downloaded By: " + company.getCompanyName()
                ))
        );
        byte[] pdf = pdfExportService.buildReportPdf(
                "Artist Portfolio — " + artist.getFullName(),
                "Entertainment World Verified Talent Dossier",
                sections
        );
        String safeFile = (artist.getFullName() == null ? "artist" : artist.getFullName().replaceAll("[^a-zA-Z0-9_-]", "_")) + "_portfolio.pdf";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeFile + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/artists/recommended")
    public ResponseEntity<?> getRecommendedArtists(@RequestParam(value = "tier", defaultValue = "PLATINUM") String tier,
                                                   @RequestParam(value = "projectId", required = false) Long projectId,
                                                   @RequestParam(value = "professionalType", defaultValue = "ALL") String professionalType,
                                                   HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        if (activePass) {
            if ("AI_MATCH".equalsIgnoreCase(tier)) {
                authHelper.requireTierAtLeast(company, 3, "AI Best Match Scoring");
            } else {
                authHelper.requireTierAtLeast(company, 2, "Recommended Talent Directory");
            }
        }
        Set<Long> unlockedIds = getUnlockedContactIds(company.getId());
        Set<Long> savedIds = getSavedArtistIds(company.getId());
        Map<String, UserRole> roleByEmail = profTypeHelper.loadRoleByEmail();

        List<SearchHistoryEntry> history = searchHistoryRepo.findTop10ByCompanyIdOrderBySearchedAtDesc(company.getId());
        Set<String> preferredCats = history.stream()
                .map(SearchHistoryEntry::getCategory)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<CastingProject> projects = projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId());
        CastingProject refProject = projectId != null
                ? projectRepo.findByIdAndCompanyId(projectId, company.getId()).orElse(projects.isEmpty() ? null : projects.get(0))
                : (projects.isEmpty() ? null : projects.get(0));

        List<ArtistProfile> all = artistRepo.findAll().stream()
                .filter(this::isPublicProfileVisible)
                .filter(a -> profTypeHelper.matchesFilter(a, roleByEmail, professionalType))
                .toList();
        List<ArtistProfile> candidates;
        if ("AI_MATCH".equalsIgnoreCase(tier)) {
            candidates = all;
        } else {
            candidates = all.stream()
                    .filter(a -> "FEATURED".equalsIgnoreCase(tier) ? a.isFeaturedTier() : a.isPlatinumTier())
                    .toList();
            if (candidates.isEmpty()) candidates = all.stream().limit(8).toList();
        }

        record ScoredArtist(ArtistProfile artist, int score, List<String> reasons) {}
        List<ScoredArtist> scored = candidates.stream().map(a -> {
            int score = 56;
            List<String> reasons = new ArrayList<>();
            if (refProject != null) {
                if (refProject.getTargetCategory() != null && (refProject.getTargetCategory().equalsIgnoreCase(a.getCategory())
                        || (a.getSecondaryRoles() != null && a.getSecondaryRoles().toLowerCase(Locale.ROOT).contains(refProject.getTargetCategory().toLowerCase(Locale.ROOT))))) {
                    score += 18;
                    reasons.add("Role match: " + refProject.getTargetCategory());
                }
                if (refProject.getTargetGender() != null && ("Any".equalsIgnoreCase(refProject.getTargetGender()) || refProject.getTargetGender().equalsIgnoreCase(a.getGender()))) {
                    score += 5;
                }
                if (a.getAge() >= refProject.getAgeMin() && a.getAge() <= refProject.getAgeMax()) {
                    score += 8;
                    reasons.add("Age " + a.getAge() + " fits (" + refProject.getAgeMin() + "-" + refProject.getAgeMax() + ")");
                }
                if (refProject.getProjectLanguage() != null && a.getLanguages() != null && a.getLanguages().toLowerCase(Locale.ROOT).contains(refProject.getProjectLanguage().toLowerCase(Locale.ROOT))) {
                    score += 7;
                    reasons.add("Speaks " + refProject.getProjectLanguage());
                }
                if (refProject.getLocation() != null && a.getCity() != null && refProject.getLocation().toLowerCase(Locale.ROOT).contains(a.getCity().toLowerCase(Locale.ROOT))) {
                    score += 5;
                    reasons.add("Based in " + a.getCity());
                }
            }
            if (preferredCats.contains(a.getCategory())) {
                score += 6;
                reasons.add("Recent search match");
            }
            if (a.isProfileVerified()) {
                score += 4;
                reasons.add("Verified profile");
            }
            if (a.isHasVideo()) {
                score += 3;
                reasons.add("Has showreel video");
            }
            return new ScoredArtist(a, Math.min(99, score), reasons);
        }).sorted((x, y) -> {
            int cmp = Integer.compare(y.score(), x.score());
            return cmp != 0 ? cmp : Integer.compare(y.artist().getViewsCount(), x.artist().getViewsCount());
        }).toList();

        ArtistProfile rising = all.stream().filter(ArtistProfile::isRisingStar).findFirst()
                .orElse(all.isEmpty() ? null : all.get(0));
        List<Map<String, Object>> artistViews = scored.stream().map(sa -> {
            Map<String, Object> v = toArtistView(sa.artist(), unlockedIds.contains(sa.artist().getId()), savedIds.contains(sa.artist().getId()), roleByEmail, activePass);
            v.put("matchScore", sa.score());
            v.put("matchReasons", sa.reasons());
            return v;
        }).toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tier", tier);
        result.put("hasActivePass", activePass);
        result.put("risingStar", rising != null ? toArtistView(rising, unlockedIds.contains(rising.getId()), savedIds.contains(rising.getId()), roleByEmail, activePass) : null);
        result.put("searchSignals", history);
        result.put("projects", projects.stream().map(p -> Map.of("id", p.getId(), "projectTitle", p.getProjectTitle())).toList());
        result.put("activeProjectId", refProject != null ? refProject.getId() : null);
        result.put("artists", artistViews);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/artists/bulk-action")
    public ResponseEntity<?> bulkAction(@RequestBody Map<String, Object> body, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        String action = String.valueOf(body.getOrDefault("action", ""));
        List<?> rawIds = (List<?>) body.getOrDefault("artistIds", List.of());
        List<Long> artistIds = rawIds.stream().map(o -> Long.valueOf(String.valueOf(o))).toList();
        if (artistIds.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Select at least one artist first."));
        }

        if ("INVITE_AUDITION".equalsIgnoreCase(action)) {
            int remainingInvites = Math.max(0, company.getAuditionInvitesTotal() - company.getAuditionInvitesUsed());
            if (remainingInvites < artistIds.size()) {
                return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED)
                        .body(Map.of("error", "Not enough Audition Invites left on your pass. Please upgrade your subscription pass."));
            }
            Long projectId = body.get("projectId") != null ? Long.valueOf(String.valueOf(body.get("projectId"))) : null;
            List<CastingProject> companyProjects = projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId());
            CastingProject targetProject = null;
            if (projectId != null) {
                targetProject = projectRepo.findByIdAndCompanyId(projectId, company.getId()).orElse(null);
            } else if (!companyProjects.isEmpty()) {
                targetProject = companyProjects.get(0);
            }
            if (targetProject == null) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Create at least one Casting Project before sending bulk audition invitations."));
            }

            final Long resolvedProjectId = targetProject.getId();
            Map<Long, ArtistProfile> artistsById = artistRepo.findAllById(artistIds).stream()
                    .collect(Collectors.toMap(ArtistProfile::getId, a -> a));
            int invitedCount = 0;
            int skippedLocked = 0;
            Set<String> lockedStatuses = Set.of("SELECTED", "OFFER_SENT", "OFFER_ACCEPTED", "CONTRACT_SIGNED", "CONFIRMED");
            Set<Long> lockedArtistIdsInProj = appRepo.findByProjectIdOrderByAppliedAtDesc(resolvedProjectId).stream()
                    .filter(existingApp -> existingApp.getStatus() != null
                            && lockedStatuses.contains(existingApp.getStatus().trim().toUpperCase(Locale.ROOT)))
                    .map(ProjectApplication::getArtistId)
                    .collect(Collectors.toSet());
            for (Long aid : artistIds) {
                ArtistProfile artist = artistsById.get(aid);
                if (artist == null) continue;
                if (lockedArtistIdsInProj.contains(aid)) {
                    skippedLocked++;
                    continue;
                }

                ProjectApplication pa = appRepo.findFirstByProjectIdAndArtistIdOrderByIdDesc(resolvedProjectId, aid)
                        .orElseGet(ProjectApplication::new);
                if (pa.getId() != null && pa.getStatus() != null
                        && lockedStatuses.contains(pa.getStatus().trim().toUpperCase(Locale.ROOT))) {
                    skippedLocked++;
                    continue;
                }
                pa.setProjectId(resolvedProjectId);
                pa.setArtistId(aid);
                if (pa.getRoleName() == null || pa.getRoleName().isBlank()) {
                    pa.setRoleName(targetProject.getTargetCategory() != null ? targetProject.getTargetCategory() : "Invited Talent");
                }
                pa.setStatus("INVITED");
                pa.setUpdatedAt(LocalDateTime.now());
                ProjectApplication savedApp = appRepo.save(pa);

                AuditionSchedule schedule = auditionRepo.findByArtistIdOrderByAuditionDateAscIdDesc(aid).stream()
                        .filter(au -> Objects.equals(au.getProjectId(), resolvedProjectId)
                                && Objects.equals(au.getCompanyId(), company.getId())
                                && !"CANCELLED".equalsIgnoreCase(au.getStatus()))
                        .findFirst()
                        .orElseGet(AuditionSchedule::new);
                if (schedule.getId() == null) {
                    schedule.setCompanyId(company.getId());
                    schedule.setProjectId(resolvedProjectId);
                    schedule.setArtistId(aid);
                    schedule.setApplicationId(savedApp.getId());
                    schedule.setRoleName(savedApp.getRoleName());
                    String mode = targetProject.getAuditionType() != null && !targetProject.getAuditionType().isBlank()
                            ? targetProject.getAuditionType() : "Online";
                    schedule.setAuditionMode(mode);
                    LocalDate audDate = targetProject.getAuditionDate() != null && !targetProject.getAuditionDate().isBefore(LocalDate.now())
                            ? targetProject.getAuditionDate() : LocalDate.now().plusDays(2);
                    schedule.setAuditionDate(audDate);
                    schedule.setAuditionTime("11:00 AM");
                    schedule.setLocationOrLink("Online".equalsIgnoreCase(mode)
                            ? "https://meet.entertainmentworld.in/room-" + (100 + aid)
                            : (targetProject.getAuditionLocation() != null ? targetProject.getAuditionLocation() : company.getCompanyAddress()));
                    schedule.setInvitationMessage("You are invited for an audition for '"
                            + targetProject.getProjectTitle() + "' (" + savedApp.getRoleName() + ").");
                    schedule.setInvitationSent(true);
                    schedule.setAuditionVideoUrl(artist.getVideoUrl());
                    schedule.setStatus("SCHEDULED");
                    schedule.setCreatedAt(LocalDateTime.now());
                } else {
                    schedule.setApplicationId(savedApp.getId());
                    schedule.setUpdatedAt(LocalDateTime.now());
                }
                AuditionSchedule savedSchedule = auditionRepo.save(schedule);

                notificationService.notifyActor(
                        artist,
                        "Audition Invitation: " + targetProject.getProjectTitle(),
                        schedule.getInvitationMessage(),
                        "AUDITION_INVITATION",
                        savedSchedule.getId()
                );
                invitedCount++;
            }
            if (invitedCount == 0 && skippedLocked > 0) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                        "error", "Selected artist(s) are already Cast / Locked in this project and were kept Locked."));
            }
            if (invitedCount == 0) {
                return ResponseEntity.badRequest().body(Map.of("error", "No valid artist profiles found for selected IDs."));
            }
            company.setAuditionInvitesUsed(company.getAuditionInvitesUsed() + invitedCount);
            companyRepo.save(company);
            notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                    "Audition Invites Dispatched",
                    invitedCount + " artist(s) were invited to audition for '" + targetProject.getProjectTitle() + "'.");
            String msg = "Invited " + invitedCount + " artist(s) to audition."
                    + (skippedLocked > 0 ? " (" + skippedLocked + " already-locked artist(s) kept Cast / Locked.)" : "");
            return ResponseEntity.ok(Map.of("message", msg, "invitedCount", invitedCount, "skippedLocked", skippedLocked));
        }

        if ("TAG_FOLDER".equalsIgnoreCase(action)) {
            Long folderId = body.get("folderId") != null ? Long.valueOf(String.valueOf(body.get("folderId"))) : null;
            List<ArtistFolder> folders = ensureFoldersForCompany(company.getId());
            ArtistFolder targetFolder = (folderId != null)
                    ? folderRepo.findByIdAndCompanyId(folderId, company.getId()).orElse(folders.get(0))
                    : folders.get(0);
            int added = 0;
            for (Long aid : artistIds) {
                if (folderItemRepo.findByCompanyIdAndFolderIdAndArtistId(company.getId(), targetFolder.getId(), aid).isEmpty()) {
                    ArtistFolderItem item = new ArtistFolderItem();
                    item.setCompanyId(company.getId());
                    item.setFolderId(targetFolder.getId());
                    item.setArtistId(aid);
                    folderItemRepo.save(item);
                    added++;
                }
            }
            return ResponseEntity.ok(Map.of("message", "Tagged " + added + " artist(s) into folder '" + targetFolder.getFolderName() + "'."));
        }

        return ResponseEntity.badRequest().body(Map.of("error", "Unsupported bulk action: " + action));
    }

    @GetMapping("/artists/export-excel")
    public ResponseEntity<byte[]> exportExcel(@RequestParam(value = "ids", required = false) String ids, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTierAtLeast(company, 2, "Bulk Excel Artist Export");
        Set<Long> unlockedIds = getUnlockedContactIds(company.getId());
        Set<Long> filterIds = (ids == null || ids.isBlank()) ? Set.of() :
                Arrays.stream(ids.split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .map(Long::valueOf)
                        .collect(Collectors.toSet());

        List<ArtistProfile> rows = artistRepo.findAll().stream()
                .filter(a -> filterIds.isEmpty() || filterIds.contains(a.getId()))
                .toList();

        StringBuilder sb = new StringBuilder("\uFEFF"); // UTF-8 BOM for clean Excel opening
        sb.append("Artist ID\tFull Name\tCategory\tGender\tAge\tCity\tExpertise\tLanguages\tAgency\tHas Video\tContact Email\tContact Phone\n");
        for (ArtistProfile a : rows) {
            boolean unlocked = unlockedIds.contains(a.getId());
            sb.append(a.getId()).append('\t')
              .append(cleanCell(a.getFullName())).append('\t')
              .append(cleanCell(a.getCategory())).append('\t')
              .append(cleanCell(a.getGender())).append('\t')
              .append(a.getAge()).append('\t')
              .append(cleanCell(a.getCity())).append('\t')
              .append(cleanCell(a.getExpertise())).append('\t')
              .append(cleanCell(a.getLanguages())).append('\t')
              .append(cleanCell(a.getAgencyName())).append('\t')
              .append(a.isHasVideo() ? "Yes" : "No").append('\t')
              .append(unlocked ? cleanCell(a.getEmail()) : "Locked (Unlock Contact)").append('\t')
              .append(unlocked ? cleanCell(a.getPhone()) : maskPhone(a.getPhone())).append('\n');
        }

        byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"entertainment-world-artists.xls\"")
                .contentType(MediaType.parseMediaType("application/vnd.ms-excel; charset=UTF-8"))
                .body(bytes);
    }

    @PostMapping("/artists/{artistId}/view-portfolio")
    public ResponseEntity<?> viewPortfolio(@PathVariable("artistId") Long artistId, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        ArtistProfile artist = artistRepo.findById(artistId)
                .orElseThrow(() -> new IllegalArgumentException("Artist not found"));

        boolean alreadyViewed = historyRepo.existsByCompanyIdAndArtistIdAndViewType(company.getId(), artistId, "PORTFOLIO_VIEW");
        if (!alreadyViewed) {
            if (company.getPortfolioViewsTotal() == 0 && authHelper.resolveTierLevel(company) >= 3) {
                company.setPortfolioViewsTotal(-1);
            }
            if (company.getPortfolioViewsTotal() >= 0 && company.getPortfolioViewsUsed() >= company.getPortfolioViewsTotal()) {
                return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED)
                        .body(Map.of("error", "Portfolio view quota exhausted. Please upgrade your subscription pass."));
            }
            company.setPortfolioViewsUsed(company.getPortfolioViewsUsed() + 1);
            companyRepo.save(company);
            ContactPortfolioHistory h = new ContactPortfolioHistory();
            h.setCompanyId(company.getId());
            h.setArtistId(artistId);
            h.setViewType("PORTFOLIO_VIEW");
            h.setTierType("PAID");
            historyRepo.save(h);
        }

        boolean unlocked = historyRepo.existsByCompanyIdAndArtistIdAndViewType(company.getId(), artistId, "CONTACT_VIEW");
        boolean saved = getSavedArtistIds(company.getId()).contains(artistId);
        return ResponseEntity.ok(Map.of(
                "artist", toArtistView(artist, unlocked, saved),
                "company", authHelper.toSafeCompanyMap(company)
        ));
    }

    @PostMapping("/artists/{artistId}/unlock-contact")
    public ResponseEntity<?> unlockContact(@PathVariable("artistId") Long artistId, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        ArtistProfile artist = artistRepo.findById(artistId)
                .orElseThrow(() -> new IllegalArgumentException("Artist not found"));

        boolean alreadyUnlocked = historyRepo.existsByCompanyIdAndArtistIdAndViewType(company.getId(), artistId, "CONTACT_VIEW");
        if (!alreadyUnlocked) {
            if (company.getContactViewsUsed() >= company.getContactViewsTotal()) {
                return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED)
                        .body(Map.of("error", "Contact view limit reached (" + company.getContactViewsTotal() + "). Upgrade your pass to unlock more contacts."));
            }
            company.setContactViewsUsed(company.getContactViewsUsed() + 1);
            companyRepo.save(company);

            ContactPortfolioHistory h = new ContactPortfolioHistory();
            h.setCompanyId(company.getId());
            h.setArtistId(artistId);
            h.setViewType("CONTACT_VIEW");
            h.setTierType("PAID");
            historyRepo.save(h);
        }

        boolean saved = getSavedArtistIds(company.getId()).contains(artistId);
        return ResponseEntity.ok(Map.of(
                "artist", toArtistView(artist, true, saved),
                "company", authHelper.toSafeCompanyMap(company)
        ));
    }

    @GetMapping("/folders")
    public ResponseEntity<?> getFoldersAndArtists(
            @RequestParam(value = "folderId", required = false) Long folderId,
            @RequestParam(value = "category", required = false, defaultValue = "All") String category,
            @RequestParam(value = "city", required = false, defaultValue = "") String city,
            @RequestParam(value = "professionalType", required = false, defaultValue = "ALL") String professionalType,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        List<ArtistFolder> folders = folderRepo.findByCompanyIdOrderByIdAsc(company.getId());
        List<ArtistFolderItem> items = (folderId == null || folderId <= 0)
                ? folderItemRepo.findByCompanyIdOrderBySavedAtDesc(company.getId())
                : folderItemRepo.findByCompanyIdAndFolderIdOrderBySavedAtDesc(company.getId(), folderId);

        Map<Long, ArtistProfile> artistById = artistRepo.findAll().stream()
                .collect(Collectors.toMap(ArtistProfile::getId, a -> a));
        Map<String, UserRole> roleByEmail = profTypeHelper.loadRoleByEmail();
        Set<Long> unlockedIds = getUnlockedContactIds(company.getId());
        String cityLc = city.trim().toLowerCase(Locale.ROOT);

        // Deduplicate artists when viewing "All Artists"
        Map<Long, ArtistProfile> orderedUnique = new LinkedHashMap<>();
        for (ArtistFolderItem it : items) {
            ArtistProfile a = artistById.get(it.getArtistId());
            if (a != null) orderedUnique.putIfAbsent(a.getId(), a);
        }

        List<Map<String, Object>> artists = orderedUnique.values().stream()
                .filter(a -> profTypeHelper.matchesFilter(a, roleByEmail, professionalType))
                .filter(a -> "All".equalsIgnoreCase(category) || (a.getCategory() != null && a.getCategory().equalsIgnoreCase(category)))
                .filter(a -> cityLc.isEmpty() || (a.getCity() != null && a.getCity().toLowerCase(Locale.ROOT).contains(cityLc)))
                .map(a -> toArtistView(a, unlockedIds.contains(a.getId()), true, roleByEmail, activePass))
                .toList();

        List<Map<String, Object>> folderViews = folders.stream().map(f -> Map.<String, Object>of(
                "id", f.getId(),
                "folderName", f.getFolderName() != null ? f.getFolderName() : "Saved",
                "count", folderItemRepo.findByCompanyIdAndFolderIdOrderBySavedAtDesc(company.getId(), f.getId()).size()
        )).toList();

        return ResponseEntity.ok(Map.of(
                "folders", folderViews,
                "totalSaved", folderItemRepo.findByCompanyIdOrderBySavedAtDesc(company.getId()).stream().map(ArtistFolderItem::getArtistId).distinct().count(),
                "artists", artists
        ));
    }

    @PostMapping("/folders")
    public ResponseEntity<?> createFolder(@RequestBody Map<String, String> body, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        String name = body.getOrDefault("folderName", "").trim();
        if (name.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Folder name is required."));
        }
        if (folderRepo.findByCompanyIdAndFolderNameIgnoreCase(company.getId(), name).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Folder already exists."));
        }
        ArtistFolder folder = new ArtistFolder();
        folder.setCompanyId(company.getId());
        folder.setFolderName(name);
        return ResponseEntity.status(HttpStatus.CREATED).body(folderRepo.save(folder));
    }

    @DeleteMapping("/folders/{id}")
    @Transactional
    public ResponseEntity<?> deleteFolder(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        ArtistFolder folder = folderRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Folder not found"));
        folderItemRepo.deleteByCompanyIdAndFolderId(company.getId(), folder.getId());
        folderRepo.delete(folder);
        return ResponseEntity.ok(Map.of("message", "Folder deleted"));
    }

    @PostMapping("/folders/toggle/{artistId}")
    @Transactional
    public ResponseEntity<?> toggleArtistSave(@PathVariable("artistId") Long artistId,
                                              @RequestParam(value = "folderId", required = false) Long folderId,
                                              HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        List<ArtistFolder> folders = ensureFoldersForCompany(company.getId());
        ArtistFolder target = (folderId != null)
                ? folderRepo.findByIdAndCompanyId(folderId, company.getId()).orElse(folders.get(0))
                : folders.get(0);

        Optional<ArtistFolderItem> existing = folderItemRepo.findByCompanyIdAndFolderIdAndArtistId(
                company.getId(), target.getId(), artistId);
        if (existing.isPresent()) {
            folderItemRepo.delete(existing.get());
            return ResponseEntity.ok(Map.of("saved", false, "folderName", target.getFolderName()));
        } else {
            ArtistFolderItem item = new ArtistFolderItem();
            item.setCompanyId(company.getId());
            item.setFolderId(target.getId());
            item.setArtistId(artistId);
            folderItemRepo.save(item);
            return ResponseEntity.ok(Map.of("saved", true, "folderName", target.getFolderName()));
        }
    }

    @GetMapping("/transactions")
    public ResponseEntity<?> getTransactions(
            @RequestParam(value = "viewType", defaultValue = "ALL") String viewType,
            @RequestParam(value = "tier", defaultValue = "ALL") String tier,
            @RequestParam(value = "sort", defaultValue = "RECENT") String sort,
            @RequestParam(value = "professionalType", defaultValue = "ALL") String professionalType,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        authHelper.requireCompanyOwner(session);
        List<ContactPortfolioHistory> allLogs = historyRepo.findByCompanyIdOrderByViewedAtDesc(company.getId());
        List<ContactPortfolioHistory> logs = ("ALL".equalsIgnoreCase(viewType) || viewType.isBlank())
                ? allLogs
                : allLogs.stream().filter(h -> viewType.equalsIgnoreCase(h.getViewType())).toList();
        Map<Long, ArtistProfile> artistById = artistRepo.findAll().stream()
                .collect(Collectors.toMap(ArtistProfile::getId, a -> a));
        Map<String, UserRole> roleByEmail = profTypeHelper.loadRoleByEmail();
        Set<Long> unlockedIds = getUnlockedContactIds(company.getId());
        Set<Long> savedIds = getSavedArtistIds(company.getId());

        List<Map<String, Object>> viewedItems = logs.stream()
                .filter(h -> "ALL".equalsIgnoreCase(tier) || (h.getTierType() != null && h.getTierType().equalsIgnoreCase(tier)))
                .map(h -> {
                    ArtistProfile a = artistById.get(h.getArtistId());
                    if (a == null || !profTypeHelper.matchesFilter(a, roleByEmail, professionalType)) return null;
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("historyId", h.getId());
                    m.put("viewType", h.getViewType());
                    m.put("tierType", h.getTierType());
                    m.put("viewedAt", h.getViewedAt() != null ? h.getViewedAt().toString() : "");
                    m.put("artist", toArtistView(a, unlockedIds.contains(a.getId()), savedIds.contains(a.getId()), roleByEmail, activePass));
                    return m;
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(ArrayList::new));

        if ("OLDEST".equalsIgnoreCase(sort)) {
            Collections.reverse(viewedItems);
        }

        long contactViewsLogged = allLogs.stream().filter(h -> "CONTACT_VIEW".equalsIgnoreCase(h.getViewType())).count();
        long portfolioViewsLogged = allLogs.stream().filter(h -> "PORTFOLIO_VIEW".equalsIgnoreCase(h.getViewType())).count();
        Map<String, Long> viewCounts = Map.of(
                "total", (long) allLogs.size(),
                "contactViews", contactViewsLogged,
                "portfolioViews", portfolioViewsLogged
        );

        List<Map<String, Object>> searchHistory = searchHistoryRepo.findTop10ByCompanyIdOrderBySearchedAtDesc(company.getId()).stream()
                .map(s -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", s.getId());
                    m.put("category", s.getCategory() != null ? s.getCategory() : "All");
                    m.put("city", s.getCity() != null ? s.getCity() : "");
                    m.put("keyword", s.getKeyword() != null ? s.getKeyword() : "");
                    m.put("searchedAt", s.getSearchedAt() != null ? s.getSearchedAt().toString() : "");
                    return m;
                })
                .toList();

        List<Map<String, Object>> expensePayments = expenseRepo.findByCompanyIdOrderByExpenseDateDescIdDesc(company.getId()).stream()
                .map(ex -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", ex.getId());
                    m.put("title", ex.getTitle());
                    m.put("category", ex.getCategory());
                    m.put("amountInr", ex.getAmountInr());
                    m.put("paymentStatus", ex.getPaymentStatus());
                    m.put("paymentMethod", ex.getPaymentMethod());
                    m.put("expenseDate", ex.getExpenseDate() != null ? ex.getExpenseDate().toString() : "");
                    return m;
                })
                .toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("company", toCompanyMapWithLiveFollowers(company));
        result.put("passes", passRepo.findAllByOrderByDisplayOrderAsc());
        result.put("viewedItems", viewedItems);
        result.put("viewCounts", viewCounts);
        result.put("purchaseHistory", paymentRepo.findByCompanyIdOrderByPaidAtDesc(company.getId()));
        result.put("searchHistory", searchHistory);
        result.put("expensePayments", expensePayments);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/notifications/read-all")
    public ResponseEntity<?> markNotificationsRead(HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        List<CompanyNotification> all = notificationRepo.findByCompanyIdOrderByCreatedAtDesc(company.getId());
        all.forEach(n -> n.setReadFlag(true));
        notificationRepo.saveAll(all);
        return ResponseEntity.ok(Map.of("unreadNotifications", 0));
    }

    private Set<Long> getUnlockedContactIds(Long companyId) {
        return historyRepo.findByCompanyIdAndViewTypeOrderByViewedAtDesc(companyId, "CONTACT_VIEW")
                .stream().map(ContactPortfolioHistory::getArtistId).collect(Collectors.toSet());
    }

    private Set<Long> getSavedArtistIds(Long companyId) {
        return folderItemRepo.findByCompanyIdOrderBySavedAtDesc(companyId)
                .stream().map(ArtistFolderItem::getArtistId).collect(Collectors.toSet());
    }

    private Map<String, Object> toProjectSummary(CastingProject p, CastingCompany company) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("projectTitle", p.getProjectTitle());
        m.put("projectType", p.getProjectType());
        m.put("productionHouseName", p.getProductionHouseName());
        m.put("castingCompanyName", p.getCastingCompanyName() != null ? p.getCastingCompanyName() : company.getCompanyName());
        m.put("projectDetails", p.getProjectDetails());
        m.put("projectLanguage", p.getProjectLanguage());
        m.put("projectStage", p.getProjectStage());

        m.put("targetCategory", p.getTargetCategory());
        m.put("targetGender", p.getTargetGender());
        m.put("ageMin", p.getAgeMin());
        m.put("ageMax", p.getAgeMax());
        m.put("heightRequirement", p.getHeightRequirement());
        m.put("preferredAppearance", p.getPreferredAppearance());
        m.put("experienceLevel", p.getExperienceLevel());
        m.put("artistsRequiredCount", p.getArtistsRequiredCount());
        m.put("roleDescription", p.getRoleDescription());
        m.put("characterName", p.getCharacterName());

        m.put("location", p.getLocation());
        m.put("auditionLocation", p.getAuditionLocation());
        m.put("auditionDate", p.getAuditionDate());
        m.put("auditionType", p.getAuditionType());
        m.put("shootingStartDate", p.getShootingStartDate());
        m.put("shootingEndDate", p.getShootingEndDate());
        m.put("shootingDuration", p.getShootingDuration());
        m.put("availabilityRequirements", p.getAvailabilityRequirements());
        m.put("durationType", p.getDurationType());

        m.put("paymentType", p.getPaymentType());
        m.put("budget", p.getBudget());
        m.put("paymentBasis", p.getPaymentBasis());
        m.put("accommodationProvided", p.getAccommodationProvided());
        m.put("foodProvided", p.getFoodProvided());
        m.put("travelExpensesCovered", p.getTravelExpensesCovered());

        m.put("auditionProcess", p.getAuditionProcess());
        m.put("auditionInstructions", p.getAuditionInstructions());
        m.put("selfIntroVideoRequired", p.getSelfIntroVideoRequired());
        m.put("portfolioRequired", p.getPortfolioRequired());
        m.put("auditionScript", p.getAuditionScript());
        m.put("lastDateToApply", p.getLastDateToApply());
        m.put("onlineAuditionEnabled", p.isOnlineAuditionEnabled());

        m.put("requiredPhotographs", p.getRequiredPhotographs());
        m.put("introVideoRequirement", p.getIntroVideoRequirement());
        m.put("actingPortfolioRequirement", p.getActingPortfolioRequirement());
        m.put("previousWorkLinksReq", p.getPreviousWorkLinksReq());
        m.put("applicantContactReq", p.getApplicantContactReq());
        m.put("additionalDocumentsReq", p.getAdditionalDocumentsReq());

        m.put("castingDirectorName", p.getCastingDirectorName());
        m.put("contactEmail", p.getContactEmail());
        m.put("contactNumber", p.getContactNumber());
        m.put("whatsappNumber", p.getWhatsappNumber());
        m.put("websiteOrSocialLinks", p.getWebsiteOrSocialLinks());

        m.put("projectPosterPath", p.getProjectPosterPath());
        m.put("referenceImagePathsJson", p.getReferenceImagePathsJson());
        m.put("characterLookPathsJson", p.getCharacterLookPathsJson());
        m.put("auditionScriptPdfPath", p.getAuditionScriptPdfPath());
        m.put("projectPromotionalImagePath", p.getProjectPromotionalImagePath());

        m.put("tags", p.getTags());
        m.put("storyline", p.getStoryline());
        m.put("genre", p.getGenre());
        m.put("directorName", p.getDirectorName());
        m.put("producerName", p.getProducerName());
        m.put("totalEstimatedBudget", p.getTotalEstimatedBudget());
        m.put("requiresExternalInvestment", p.isRequiresExternalInvestment());
        m.put("alreadyRaisedAmount", p.getAlreadyRaisedAmount() != null ? p.getAlreadyRaisedAmount() : BigDecimal.ZERO);
        m.put("requiredInvestmentAmount", p.getRequiredInvestmentAmount());
        m.put("investmentPurpose", p.getInvestmentPurpose());
        m.put("fundingDeadline", p.getFundingDeadline());
        m.put("investmentProposal", p.getInvestmentProposal());
        m.put("expectedReturns", p.getExpectedReturns());
        m.put("investmentVisibility", p.getInvestmentVisibility());
        m.put("fundraisingApprovalStatus", p.getFundraisingApprovalStatus());
        m.put("fundraisingAdminRemarks", p.getFundraisingAdminRemarks());
        m.put("fundraisingSubmittedAt", p.getFundraisingSubmittedAt());
        m.put("fundraisingReviewedAt", p.getFundraisingReviewedAt());
        m.put("fundraisingReviewedBy", p.getFundraisingReviewedBy());
        List<ActingRequirement> projectRoles = actingReqRepo.findByProjectIdOrderByIdAsc(p.getId());
        m.put("actingRequirementsCount", projectRoles.size());
        m.put("characters", projectRoles.stream().map(r -> {
            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("id", r.getId());
            cm.put("sourceCharacterId", r.getSourceCharacterId());
            cm.put("characterName", r.getCharacterName());
            cm.put("description", r.getDescription());
            cm.put("genderPreference", r.getGenderPreference());
            cm.put("ageMin", r.getAgeMin());
            cm.put("ageMax", r.getAgeMax());
            cm.put("language", r.getLanguage());
            cm.put("requiredSkills", r.getRequiredSkills());
            cm.put("artistsRequiredCount", r.getArtistsRequiredCount());
            cm.put("status", r.getStatus());
            return cm;
        }).toList());

        boolean fromFr = p.getSourceFaceRequestId() != null || "FACE_REQUEST".equalsIgnoreCase(p.getProjectSource());
        m.put("projectSource", fromFr ? "FACE_REQUEST" : "LEGACY_CC");
        m.put("projectSourceLabel", fromFr ? "From Production House" : "Legacy (created by Casting Company)");
        m.put("sourceFaceRequestId", p.getSourceFaceRequestId());
        m.put("productionHouseId", p.getProductionHouseId());
        m.put("productionHouseVerified", p.isProductionHouseVerified());
        m.put("workflowStatus", p.getWorkflowStatus() != null && !p.getWorkflowStatus().isBlank() ? p.getWorkflowStatus() : p.getStatus());
        m.put("updatedByProductionNotice", p.isUpdatedByProductionNotice());
        m.put("updatedByProductionAt", p.getUpdatedByProductionAt());
        m.put("castingNotes", p.getCastingNotes());

        long frInvitesCount = (fromFr && frInviteRepo != null && p.getSourceFaceRequestId() != null)
                ? frInviteRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(p.getSourceFaceRequestId()).size()
                : auditionRepo.findByCompanyIdOrderByAuditionDateAscIdDesc(company.getId()).stream().filter(au -> p.getId().equals(au.getProjectId())).count();
        long frShortlistCount = (fromFr && frShortlistRepo != null && p.getSourceFaceRequestId() != null)
                ? frShortlistRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(p.getSourceFaceRequestId()).size()
                : appRepo.findByProjectIdOrderByAppliedAtDesc(p.getId()).stream().filter(pa -> "SHORTLISTED".equalsIgnoreCase(pa.getStatus())).count();
        long frBookingsCount = (fromFr && frBookingOfferRepo != null && p.getSourceFaceRequestId() != null)
                ? frBookingOfferRepo.findByFaceRequestIdOrderBySentAtDescIdDesc(p.getSourceFaceRequestId()).size()
                : 0L;
        m.put("invitesCount", frInvitesCount);
        m.put("shortlistedCount", frShortlistCount);
        m.put("bookingsCount", frBookingsCount);
        if (fromFr && frCallPostRepo != null && p.getSourceFaceRequestId() != null) {
            frCallPostRepo.findFirstByFaceRequestIdOrderByIdDesc(p.getSourceFaceRequestId()).ifPresent(cp -> {
                m.put("castingCallPostId", cp.getId());
                m.put("castingCallPostStatus", cp.getStatus());
                m.put("castingCallPostCode", cp.getPostCode());
            });
        }
        m.put("openForInvestment", p.isOpenForInvestment());
        m.put("fundingGoal", p.getFundingGoal());
        m.put("amountRaised", p.getAmountRaised() != null ? p.getAmountRaised() : BigDecimal.ZERO);
        m.put("equityOrRevShareTerms", p.getEquityOrRevShareTerms());
        m.put("productionStage", p.getProductionStage());
        m.put("expectedTimeline", p.getExpectedTimeline());
        m.put("logline", p.getLogline());
        m.put("pitchDeckUrl", p.getPitchDeckUrl());
        m.put("promoted", p.isPromoted());
        m.put("status", p.getStatus());
        m.put("postedDate", p.getPostedDate());
        m.put("expiryDate", p.getExpiryDate());
        m.put("lastViewedDate", p.getLastViewedDate());
        long organicProjAppsCount;
        if (frInviteRepo != null && p.getSourceFaceRequestId() != null) {
            Set<Long> invitedIds = new HashSet<>();
            frInviteRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(p.getSourceFaceRequestId())
                    .forEach(inv -> {
                        if (inv.getArtist() != null && inv.getArtist().getId() != null) {
                            invitedIds.add(inv.getArtist().getId());
                        }
                    });
            organicProjAppsCount = appRepo.findByProjectIdOrderByAppliedAtDesc(p.getId()).stream()
                    .filter(pa -> {
                        String st = pa.getStatus() == null ? "" : pa.getStatus().trim().toUpperCase(Locale.ROOT);
                        return !"INVITED".equals(st) && !"AUDITION_INVITED".equals(st)
                                && !invitedIds.contains(pa.getArtistId());
                    })
                    .count();
        } else {
            organicProjAppsCount = appRepo.findByProjectIdOrderByAppliedAtDesc(p.getId()).stream()
                    .filter(pa -> {
                        String st = pa.getStatus() == null ? "" : pa.getStatus().trim().toUpperCase(Locale.ROOT);
                        return !"INVITED".equals(st) && !"AUDITION_INVITED".equals(st);
                    })
                    .count();
        }
        m.put("applicationsCount", organicProjAppsCount);
        m.put("companyName", company.getCompanyName());
        m.put("companyVerified", company.isVerifiedBadge());
        return m;
    }

    private String trimOrNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    private LocalDate parseDateOrNull(String val) {
        if (val == null || val.isBlank()) return null;
        return LocalDate.parse(val.trim());
    }

    private BigDecimal parseBigDecimalOrNull(String val) {
        if (val == null || val.isBlank()) return null;
        try {
            return new BigDecimal(val.trim().replace(",", ""));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String storeMultiPathsJson(MultipartFile[] files, String subFolder) {
        if (files == null || files.length == 0) return null;
        List<String> paths = new ArrayList<>();
        for (MultipartFile f : files) {
            if (f != null && !f.isEmpty()) {
                paths.add(fileStorage.store(f, subFolder));
            }
        }
        if (paths.isEmpty()) return null;
        return "[" + paths.stream()
                .map(s -> "\"" + s.replace("\"", "\\\"") + "\"")
                .collect(Collectors.joining(",")) + "]";
    }

    private boolean isPublicProfileVisible(ArtistProfile a) {
        if (a == null || a.getEmail() == null || a.getEmail().isBlank()) return true;
        return userAccountRepo.findFirstByEmailIgnoreCase(a.getEmail())
                .map(UserAccount::isPublicProfile)
                .orElse(true);
    }

    private Map<String, Object> toArtistView(ArtistProfile a, boolean contactUnlocked, boolean saved) {
        return toArtistView(a, contactUnlocked, saved, profTypeHelper.loadRoleByEmail());
    }

    private Map<String, Object> toArtistView(ArtistProfile a, boolean contactUnlocked, boolean saved,
                                             Map<String, UserRole> roleByEmail, boolean activePass) {
        Map<String, Object> m = toArtistView(a, activePass && contactUnlocked, saved, roleByEmail);
        return activePass ? m : authHelper.redactLockedTalentMap(m);
    }

    private Map<String, Object> toArtistView(ArtistProfile a, boolean contactUnlocked, boolean saved, Map<String, UserRole> roleByEmail) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("fullName", a.getFullName());
        m.put("category", a.getCategory());
        m.put("professionalType", profTypeHelper.resolveType(a, roleByEmail));
        m.put("secondaryRoles", a.getSecondaryRoles());
        m.put("gender", a.getGender());
        m.put("age", a.getAge());
        m.put("city", a.getCity());
        m.put("agencyName", a.getAgencyName());
        m.put("expertise", a.getExpertise());
        m.put("languages", a.getLanguages());
        m.put("bio", a.getBio());
        m.put("avatarUrl", a.getAvatarUrl());
        m.put("hasVideo", a.isHasVideo());
        m.put("videoTitle", a.getVideoTitle());
        m.put("videoUrl", a.getVideoUrl());
        m.put("showcaseBadge", a.isShowcaseBadge());
        m.put("platinumTier", a.isPlatinumTier());
        m.put("featuredTier", a.isFeaturedTier());
        m.put("risingStar", a.isRisingStar());
        m.put("viewsCount", a.getViewsCount());
        m.put("profileVerified", a.isProfileVerified());
        m.put("verificationStatus", a.getVerificationStatus());
        m.put("verificationNotes", a.getVerificationNotes());
        m.put("portfolioUrl", a.getPortfolioUrl());
        m.put("skills", a.getSkills());
        m.put("contactUnlocked", contactUnlocked);
        m.put("saved", saved);
        m.put("email", contactUnlocked ? a.getEmail() : maskEmail(a.getEmail()));
        m.put("phone", contactUnlocked ? a.getPhone() : maskPhone(a.getPhone()));
        UserAccount linkedUser = a.getEmail() == null ? null : userAccountRepo.findFirstByEmailIgnoreCase(a.getEmail()).orElse(null);
        if (linkedUser != null && availabilityRepo != null) {
            List<Map<String, Object>> calDates = availabilityRepo.findByUserOrderByAvailableDateAsc(linkedUser).stream()
                    .map(av -> Map.<String, Object>of(
                            "date", av.getAvailableDate().toString(),
                            "status", av.getStatus() == null ? "AVAILABLE" : av.getStatus(),
                            "note", av.getNote() == null ? "" : av.getNote()
                    ))
                    .toList();
            m.put("availabilityDates", calDates);
            m.put("availabilityLabel", linkedUser.getAvailabilityLabel());
        } else {
            m.put("availabilityDates", List.of());
            m.put("availabilityLabel", linkedUser != null ? linkedUser.getAvailabilityLabel() : "Not specified");
        }
        return m;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 6) return "+91 ******";
        return phone.substring(0, 6) + "*****";
    }

    private List<ArtistFolder> ensureFoldersForCompany(Long companyId) {
        List<ArtistFolder> folders = folderRepo.findByCompanyIdOrderByIdAsc(companyId);
        if (!folders.isEmpty()) {
            return folders;
        }
        ArtistFolder fallback = new ArtistFolder();
        fallback.setCompanyId(companyId);
        fallback.setFolderName("Saved Artists");
        return List.of(folderRepo.save(fallback));
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "****@hidden";
        int idx = email.indexOf('@');
        return email.substring(0, Math.min(3, idx)) + "****" + email.substring(idx);
    }

    private Optional<UserAccount> resolveStudioUserAccount(CastingCompany company) {
        if (company == null || company.getCompanyEmail() == null || company.getCompanyEmail().isBlank()) {
            return Optional.empty();
        }
        String email = company.getCompanyEmail().trim().toLowerCase(Locale.ROOT);
        Optional<UserAccount> castingUser = userAccountRepo.findByEmailAndRole(email, UserRole.CASTING);
        return castingUser.isPresent() ? castingUser : userAccountRepo.findFirstByEmailIgnoreCase(email);
    }

    private Map<String, Object> toSocialUserSummary(UserAccount u, boolean iFollow, boolean followsMe, String timestampKey, LocalDateTime ts) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", u.getId());
        m.put("fullName", u.getFullName() != null ? u.getFullName() : "Platform Member");
        m.put("role", u.getRole() != null ? u.getRole().name() : "");
        m.put("roleDisplayName", u.getRole() != null ? u.getRole().getDisplayName() : "Member");
        m.put("professionalCategory", u.getProfessionalCategory() != null ? u.getProfessionalCategory() : "");
        m.put("city", u.getCity() != null ? u.getCity() : "");
        m.put("organizationName", u.getOrganizationName() != null ? u.getOrganizationName() : "");
        m.put("profilePhotoUrl", com.example.demo.service.PortalBridgeService.buildPhotoUrl(u.getProfilePhotoFileName()));
        m.put("verified", u.getVerificationStatus() == VerificationStatus.APPROVED);
        m.put("iFollow", iFollow);
        m.put("followsMe", followsMe);
        if (timestampKey != null) {
            m.put(timestampKey, ts != null ? ts.toString() : "");
        }
        return m;
    }

    private List<UserFollow> resolveLiveFollowers(CastingCompany company) {
        if (userFollowRepo == null) return List.of();
        return resolveStudioUserAccount(company)
                .map(studioUser -> userFollowRepo.findByFollowing(studioUser).stream()
                        .filter(f -> f.getFollower() != null && !f.getFollower().isSuspended())
                        .sorted(Comparator.comparing(UserFollow::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                                .thenComparing(UserFollow::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList())
                .orElse(List.of());
    }

    private List<UserFollow> resolveLiveFollowing(CastingCompany company) {
        if (userFollowRepo == null) return List.of();
        return resolveStudioUserAccount(company)
                .map(studioUser -> userFollowRepo.findByFollower(studioUser).stream()
                        .filter(f -> f.getFollowing() != null && !f.getFollowing().isSuspended())
                        .sorted(Comparator.comparing(UserFollow::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                                .thenComparing(UserFollow::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList())
                .orElse(List.of());
    }

    private int resolvePendingRequestsCount(CastingCompany company) {
        if (networkConnectionRepo == null) return 0;
        return resolveStudioUserAccount(company)
                .map(studioUser -> (int) networkConnectionRepo.findByRecipientAndStatusOrderByCreatedAtDesc(studioUser, "PENDING").stream()
                        .filter(nc -> nc.getRequester() != null && !nc.getRequester().isSuspended())
                        .count())
                .orElse(0);
    }

    private Map<String, Object> toCompanyMapWithLiveFollowers(CastingCompany company) {
        Map<String, Object> companyMap = authHelper.toSafeCompanyMap(company);
        if (userFollowRepo != null) {
            int liveCount = resolveLiveFollowers(company).size();
            companyMap.put("followersCount", liveCount);
            companyMap.put("followingCount", resolveLiveFollowing(company).size());
            if (company.getFollowersCount() != liveCount) {
                company.setFollowersCount(liveCount);
                companyRepo.save(company);
            }
        }
        companyMap.put("followRequestsCount", resolvePendingRequestsCount(company));
        return companyMap;
    }

    private String cleanCell(String value) {
        if (value == null) return "";
        return value.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }
}
