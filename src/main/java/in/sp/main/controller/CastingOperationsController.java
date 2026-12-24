package in.sp.main.controller;

import com.example.demo.model.ProfessionalAvailability;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.repository.ProfessionalAvailabilityRepository;
import com.example.demo.repository.UserAccountRepository;
import in.sp.main.entity.*;
import in.sp.main.repository.*;
import in.sp.main.service.FileStorageService;
import in.sp.main.service.NotificationService;
import in.sp.main.service.PasswordService;
import in.sp.main.service.ProfessionalTypeHelper;
import in.sp.main.service.SessionAuthHelper;
import in.sp.main.service.SimplePdfExportService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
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
 * Operational modules for the Casting Company Dashboard:
 * Audition Scheduling & Reviews, Side-by-Side Comparison, Shortlist/Selection/Backup Pipeline,
 * Artist Messaging & Invitations, Analytics & PDF/Excel Reporting, Team Access Management,
 * Contracts, and Production Expense Tracking.
 */
@RestController
@RequestMapping("/api/dashboard/ops")
public class CastingOperationsController {

    private final CastingProjectRepository projectRepo;
    private final ProjectApplicationRepository appRepo;
    private final ArtistProfileRepository artistRepo;
    private final AuditionScheduleRepository auditionRepo;
    private final CommunicationMessageRepository messageRepo;
    private final CastingTeamMemberRepository teamRepo;
    private final ArtistContractRepository contractRepo;
    private final ActorOfferRepository offerRepo;
    private final ProductionExpenseRepository expenseRepo;
    private final ProductionScheduleItemRepository scheduleRepo;
    private final SubscriptionPaymentRepository paymentRepo;
    private final ContactPortfolioHistoryRepository historyRepo;
    private final ArtistFolderItemRepository folderItemRepo;
    private final CompanyNotificationRepository notificationRepo;
    private final FileStorageService fileStorage;
    private final NotificationService notificationService;
    private final SimplePdfExportService pdfExportService;
    private final SessionAuthHelper authHelper;
    private final ProfessionalTypeHelper profTypeHelper;
    private final PasswordService passwordService;

    @Autowired(required = false)
    private ProfessionalAvailabilityRepository availabilityRepo;

    @Autowired(required = false)
    private UserAccountRepository userAccountRepo;

    @Autowired(required = false)
    private com.example.demo.service.ProfessionalAvailabilitySyncService availabilitySyncService;

    @Autowired(required = false)
    private ActingRequirementRepository actingReqRepo;

    @Autowired(required = false)
    private com.example.demo.repository.FaceRequestRepository faceRequestRepo;

    @Autowired(required = false)
    private com.example.demo.repository.AuditionInviteRepository frInviteRepo;

    @Autowired(required = false)
    private com.example.demo.service.FaceRequestCastingProjectSyncService projectSyncService;

    public CastingOperationsController(CastingProjectRepository projectRepo,
                                       ProjectApplicationRepository appRepo,
                                       ArtistProfileRepository artistRepo,
                                       AuditionScheduleRepository auditionRepo,
                                       CommunicationMessageRepository messageRepo,
                                       CastingTeamMemberRepository teamRepo,
                                       ArtistContractRepository contractRepo,
                                       ActorOfferRepository offerRepo,
                                       ProductionExpenseRepository expenseRepo,
                                       ProductionScheduleItemRepository scheduleRepo,
                                       SubscriptionPaymentRepository paymentRepo,
                                       ContactPortfolioHistoryRepository historyRepo,
                                       ArtistFolderItemRepository folderItemRepo,
                                       CompanyNotificationRepository notificationRepo,
                                       FileStorageService fileStorage,
                                       NotificationService notificationService,
                                       SimplePdfExportService pdfExportService,
                                       SessionAuthHelper authHelper,
                                       ProfessionalTypeHelper profTypeHelper,
                                       PasswordService passwordService) {
        this.projectRepo = projectRepo;
        this.appRepo = appRepo;
        this.artistRepo = artistRepo;
        this.auditionRepo = auditionRepo;
        this.messageRepo = messageRepo;
        this.teamRepo = teamRepo;
        this.contractRepo = contractRepo;
        this.offerRepo = offerRepo;
        this.expenseRepo = expenseRepo;
        this.scheduleRepo = scheduleRepo;
        this.paymentRepo = paymentRepo;
        this.historyRepo = historyRepo;
        this.folderItemRepo = folderItemRepo;
        this.notificationRepo = notificationRepo;
        this.fileStorage = fileStorage;
        this.notificationService = notificationService;
        this.pdfExportService = pdfExportService;
        this.authHelper = authHelper;
        this.profTypeHelper = profTypeHelper;
        this.passwordService = passwordService;
    }

    // ==================== 1. AUDITION MANAGEMENT ====================

    @GetMapping("/auditions")
    public ResponseEntity<?> listAuditions(
            @RequestParam(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "status", required = false, defaultValue = "ALL") String status,
            @RequestParam(value = "mode", required = false, defaultValue = "ALL") String mode,
            @RequestParam(value = "professionalType", required = false, defaultValue = "ALL") String professionalType,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        authHelper.requireTeamPermission(session, "SCHEDULE_AUDITIONS", "VIEW_APPLICATIONS", "SHORTLIST_ARTISTS");
        if (projectId != null) {
            authHelper.requireProjectAccess(session, projectId);
        }
        List<CastingProject> projects = authHelper.filterProjectsForSession(
                projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId()), session);
        Map<Long, CastingProject> projectById = projects.stream()
                .collect(Collectors.toMap(CastingProject::getId, p -> p));
        Map<Long, ArtistProfile> artistById = artistRepo.findAll().stream()
                .collect(Collectors.toMap(ArtistProfile::getId, a -> a));
        Map<String, UserRole> roleByEmail = profTypeHelper.loadRoleByEmail();

        List<AuditionSchedule> all = auditionRepo.findByCompanyIdOrderByAuditionDateAscIdDesc(company.getId()).stream()
                .filter(au -> projectById.containsKey(au.getProjectId()))
                .toList();
        List<Map<String, Object>> filtered = all.stream()
                .filter(au -> projectId == null || projectId.equals(au.getProjectId()))
                .filter(au -> "ALL".equalsIgnoreCase(status) || status.equalsIgnoreCase(au.getStatus()))
                .filter(au -> "ALL".equalsIgnoreCase(mode) || mode.equalsIgnoreCase(au.getAuditionMode()))
                .filter(au -> profTypeHelper.matchesFilter(artistById.get(au.getArtistId()), roleByEmail, professionalType))
                .map(au -> toAuditionMap(au, projectById.get(au.getProjectId()), artistById.get(au.getArtistId()), roleByEmail))
                .toList();

        long scheduledCount = all.stream().filter(a -> Set.of("SCHEDULED", "RESCHEDULED", "RESCHEDULE_REQUESTED", "CONFIRMED", "ACCEPTED")
                .contains(a.getStatus() == null ? "" : a.getStatus().toUpperCase(Locale.ROOT))).count();
        long completedCount = all.stream().filter(a -> "COMPLETED".equalsIgnoreCase(a.getStatus())).count();
        long cancelledCount = all.stream().filter(a -> "CANCELLED".equalsIgnoreCase(a.getStatus()) || "DECLINED".equalsIgnoreCase(a.getStatus())).count();
        long onlineCount = all.stream().filter(a -> "Online".equalsIgnoreCase(a.getAuditionMode())).count();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total", all.size());
        stats.put("scheduled", scheduledCount);
        stats.put("completed", completedCount);
        stats.put("cancelled", cancelledCount);
        stats.put("online", onlineCount);
        stats.put("offline", all.size() - onlineCount);

        List<Map<String, Object>> compactArtists = artistRepo.findAll().stream()
                .map(this::toCompactArtist)
                .toList();
        if (!activePass) {
            filtered = filtered.stream().map(authHelper::redactLockedTalentMap).toList();
            compactArtists = compactArtists.stream().map(authHelper::redactLockedTalentMap).toList();
        }
        List<Map<String, Object>> acceptedFrProjects = projects.stream()
                .filter(p -> p.getSourceFaceRequestId() != null || "FACE_REQUEST".equalsIgnoreCase(p.getProjectSource()))
                .filter(p -> !Set.of("SENT", "REJECTED", "CANCELLED").contains(
                        (p.getWorkflowStatus() != null ? p.getWorkflowStatus() : p.getStatus() != null ? p.getStatus() : "").toUpperCase(Locale.ROOT)))
                .map(this::toCompactProject)
                .toList();
        return ResponseEntity.ok(Map.of(
                "hasActivePass", activePass,
                "auditions", filtered,
                "stats", stats,
                "projects", projects.stream().map(this::toCompactProject).toList(),
                "auditionRequestProjects", acceptedFrProjects,
                "artists", compactArtists
        ));
    }

    @GetMapping("/artists/{artistId}/availability")
    @Transactional
    public ResponseEntity<?> getArtistAvailability(
            @PathVariable("artistId") Long artistId,
            @RequestParam(value = "start", required = false) LocalDate start,
            @RequestParam(value = "end", required = false) LocalDate end,
            HttpSession session
    ) {
        authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "SCHEDULE_AUDITIONS", "VIEW_APPLICATIONS", "SHORTLIST_ARTISTS", "MANAGE_CONTRACTS");
        ArtistProfile artist = artistRepo.findById(artistId)
                .orElseThrow(() -> new IllegalArgumentException("Artist not found"));
        if (availabilitySyncService != null) {
            availabilitySyncService.syncForArtist(artist);
        }

        if (start == null && end == null) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("artistId", artist.getId());
            out.put("artistName", artist.getFullName());
            out.put("availability", loadArtistCalendarEntries(artist));
            return ResponseEntity.ok(out);
        }

        LocalDate from = start != null ? start : LocalDate.now().withDayOfMonth(1);
        LocalDate to = end != null ? end : from.plusMonths(3);
        Map<LocalDate, Map<String, Object>> byDate = new LinkedHashMap<>();

        if (availabilityRepo != null && userAccountRepo != null && artist.getEmail() != null && !artist.getEmail().isBlank()) {
            userAccountRepo.findFirstByEmailIgnoreCase(artist.getEmail().trim()).ifPresent((UserAccount ua) -> {
                for (ProfessionalAvailability av : availabilityRepo.findByUserOrderByAvailableDateAsc(ua)) {
                    LocalDate d = av.getAvailableDate();
                    if (d == null || d.isBefore(from) || d.isAfter(to)) continue;
                    String rawSt = av.getStatus() == null ? "AVAILABLE" : av.getStatus().trim().toUpperCase(Locale.ROOT);
                    String mappedSt = "AVAILABLE".equals(rawSt) ? "AVAILABLE" : "BLOCKED";
                    byDate.put(d, Map.of(
                            "date", d.toString(),
                            "status", mappedSt,
                            "note", av.getNote() != null && !av.getNote().isBlank()
                                    ? av.getNote()
                                    : ("AVAILABLE".equals(mappedSt) ? "Marked Available" : "Blocked by Artist")
                    ));
                }
            });
        }

        for (AuditionSchedule au : auditionRepo.findByArtistIdOrderByAuditionDateAscIdDesc(artistId)) {
            LocalDate d = au.getAuditionDate();
            if (d == null || d.isBefore(from) || d.isAfter(to)) continue;
            String st = au.getStatus() == null ? "" : au.getStatus().trim().toUpperCase(Locale.ROOT);
            if (Set.of("CANCELLED", "DECLINED", "REJECTED", "COMPLETED").contains(st)) continue;
            String timeNote = au.getAuditionTime() != null ? au.getAuditionTime() : "";
            String roleNote = au.getRoleName() != null ? au.getRoleName() : "";
            String note = "Audition Scheduled" + (!timeNote.isBlank() ? " (" + timeNote + ")" : "") + (!roleNote.isBlank() ? " · " + roleNote : "");
            byDate.put(d, Map.of(
                    "date", d.toString(),
                    "status", "BOOKED",
                    "note", note
            ));
        }

        return ResponseEntity.ok(byDate.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .toList());
    }

    @PostMapping("/auditions")
    public ResponseEntity<?> scheduleAudition(@RequestBody Map<String, Object> body, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "SCHEDULE_AUDITIONS");
        Long projectId = parseLong(body.get("projectId"));
        Long artistId = parseLong(body.get("artistId"));
        if (projectId == null || artistId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Project and Artist are required."));
        }
        authHelper.requireProjectAccess(session, projectId);
        CastingProject project = projectRepo.findByIdAndCompanyId(projectId, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        String projSt = project.getStatus() == null ? "" : project.getStatus().trim().toUpperCase(Locale.ROOT);
        if ("SENT".equals(projSt) || "REJECTED".equals(projSt) || "CANCELLED".equals(projSt)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Cannot send an audition request for an unaccepted or cancelled project (" + projSt + ")."));
        }
        if (project.getSourceFaceRequestId() != null && faceRequestRepo != null) {
            var frOpt = faceRequestRepo.findById(project.getSourceFaceRequestId());
            if (frOpt.isEmpty() || Set.of("SENT", "REJECTED", "CANCELLED").contains(
                    frOpt.get().getStatus() == null ? "" : frOpt.get().getStatus().trim().toUpperCase(Locale.ROOT))) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", "Face Request must be Accepted before sending Audition Requests."));
            }
        }
        ArtistProfile artist = artistRepo.findById(artistId)
                .orElseThrow(() -> new IllegalArgumentException("Artist not found"));
        authHelper.consumeAuditionInviteQuota(company, 1);

        AuditionSchedule au = new AuditionSchedule();
        au.setCompanyId(company.getId());
        au.setProjectId(project.getId());
        au.setArtistId(artist.getId());
        au.setApplicationId(parseLong(body.get("applicationId")));
        String roleName = str(body.get("roleName"), project.getTargetCategory());
        au.setRoleName(roleName);
        au.setAuditionMode(str(body.get("auditionMode"), "Online"));
        au.setAuditionDate(parseDate(body.get("auditionDate"), LocalDate.now().plusDays(2)));
        au.setAuditionTime(str(body.get("auditionTime"), "11:00 AM"));
        au.setLocationOrLink(str(body.get("locationOrLink"),
                "Online".equalsIgnoreCase(au.getAuditionMode())
                        ? "https://meet.entertainmentworld.in/room-" + (100 + artist.getId())
                        : (project.getAuditionLocation() != null ? project.getAuditionLocation() : company.getCompanyAddress())));
        String inviteMsg = str(body.get("invitationMessage"),
                "You are invited for an audition for '" + project.getProjectTitle() + "' (" + roleName + ") on "
                        + au.getAuditionDate() + " at " + au.getAuditionTime() + ".");
        au.setInvitationMessage(inviteMsg);
        au.setInvitationSent(true);
        au.setAuditionVideoUrl(str(body.get("auditionVideoUrl"), artist.getVideoUrl()));
        if (body.containsKey("shareEvaluationWithActor") && body.get("shareEvaluationWithActor") != null) {
            au.setShareEvaluationWithActor(Boolean.parseBoolean(String.valueOf(body.get("shareEvaluationWithActor"))));
        }
        au.setStatus("SCHEDULED");
        au.setCreatedAt(LocalDateTime.now());
        AuditionSchedule saved = auditionRepo.save(au);

        // Update matching application status to AUDITION_INVITED if still initial stage
        Optional<ProjectApplication> linkedApp = saved.getApplicationId() != null
                ? appRepo.findById(saved.getApplicationId())
                : appRepo.findFirstByProjectIdAndArtistIdOrderByIdDesc(project.getId(), artist.getId());
        linkedApp.ifPresent(pa -> {
            String cur = pa.getStatus() == null ? "" : pa.getStatus().toUpperCase(Locale.ROOT);
            if (Set.of("APPLIED", "SUBMITTED", "UNDER_REVIEW", "SHORTLISTED", "SUGGESTED").contains(cur)) {
                pa.setStatus("AUDITION_INVITED");
                pa.setUpdatedAt(LocalDateTime.now());
                appRepo.save(pa);
            }
        });

        // Log communication message
        CommunicationMessage msg = new CommunicationMessage();
        msg.setCompanyId(company.getId());
        msg.setArtistId(artist.getId());
        msg.setProjectId(project.getId());
        msg.setChannel("AUDITION_INVITE");
        msg.setSubject("Audition Invitation: " + project.getProjectTitle());
        msg.setMessageBody(inviteMsg + " Venue/Link: " + au.getLocationOrLink());
        msg.setSenderName(company.getRepresentativeName() + " (" + company.getCompanyName() + ")");
        msg.setSenderRole("CASTING");
        messageRepo.save(msg);

        notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                "Audition Scheduled",
                "Scheduled " + au.getAuditionMode() + " audition for " + artist.getFullName() + " on " + au.getAuditionDate() + ".");
        notificationService.notifyActor(artist,
                "Audition Invitation: " + project.getProjectTitle(),
                company.getCompanyName() + " invited you for " + au.getAuditionMode() + " audition (" + roleName + ") on "
                        + au.getAuditionDate() + " at " + au.getAuditionTime() + ".",
                "AUDITION_INVITED",
                saved.getId());
        if (projectSyncService != null) {
            projectSyncService.onOpsAuditionScheduled(project, saved, artist, roleName);
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(toAuditionMap(saved, project, artist));
    }

    @PutMapping("/auditions/{id}")
    public ResponseEntity<?> updateAudition(@PathVariable("id") Long id,
                                            @RequestBody Map<String, Object> body,
                                            HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "SCHEDULE_AUDITIONS");
        AuditionSchedule au = auditionRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Audition not found"));
        authHelper.requireProjectAccess(session, au.getProjectId());

        String prevStatus = au.getStatus();
        if (body.containsKey("auditionMode")) au.setAuditionMode(str(body.get("auditionMode"), au.getAuditionMode()));
        if (body.containsKey("auditionDate")) au.setAuditionDate(parseDate(body.get("auditionDate"), au.getAuditionDate()));
        if (body.containsKey("auditionTime")) au.setAuditionTime(str(body.get("auditionTime"), au.getAuditionTime()));
        if (body.containsKey("locationOrLink")) au.setLocationOrLink(str(body.get("locationOrLink"), au.getLocationOrLink()));
        if (body.containsKey("status")) au.setStatus(str(body.get("status"), au.getStatus()).toUpperCase(Locale.ROOT));
        if (body.containsKey("rating") && body.get("rating") != null && !String.valueOf(body.get("rating")).isBlank()) {
            int r = Integer.parseInt(String.valueOf(body.get("rating")));
            au.setRating(Math.max(1, Math.min(5, r)));
        }
        if (body.containsKey("feedback")) au.setFeedback(str(body.get("feedback"), null));
        if (body.containsKey("shareEvaluationWithActor") && body.get("shareEvaluationWithActor") != null) {
            au.setShareEvaluationWithActor(Boolean.parseBoolean(String.valueOf(body.get("shareEvaluationWithActor"))));
        }
        if (body.containsKey("auditionVideoUrl")) au.setAuditionVideoUrl(str(body.get("auditionVideoUrl"), au.getAuditionVideoUrl()));
        if (!"RESCHEDULE_REQUESTED".equalsIgnoreCase(au.getStatus())) {
            au.setRescheduleRequestedDate(null);
            au.setRescheduleRequestedTime(null);
            au.setRescheduleReason(null);
        }
        au.setUpdatedAt(LocalDateTime.now());
        AuditionSchedule saved = auditionRepo.save(au);

        CastingProject project = projectRepo.findById(saved.getProjectId()).orElse(null);
        ArtistProfile artist = artistRepo.findById(saved.getArtistId()).orElse(null);

        if ("COMPLETED".equalsIgnoreCase(saved.getStatus()) && (body.get("candidateDecision") == null || String.valueOf(body.get("candidateDecision")).isBlank())) {
            Optional<ProjectApplication> linked = saved.getApplicationId() != null
                    ? appRepo.findById(saved.getApplicationId())
                    : appRepo.findFirstByProjectIdAndArtistIdOrderByIdDesc(saved.getProjectId(), saved.getArtistId());
            linked.ifPresent(pa -> {
                String st = pa.getStatus() == null ? "" : pa.getStatus().toUpperCase(Locale.ROOT);
                if (Set.of("APPLIED", "SUBMITTED", "SHORTLISTED", "INVITED", "AUDITION_INVITED", "RESCHEDULED").contains(st)) {
                    pa.setStatus("AUDITION_COMPLETED");
                    if (saved.getRating() != null) pa.setRating(saved.getRating());
                    pa.setUpdatedAt(LocalDateTime.now());
                    appRepo.save(pa);
                }
            });
        } else if ("RESCHEDULED".equalsIgnoreCase(saved.getStatus())) {
            appRepo.findFirstByProjectIdAndArtistIdOrderByIdDesc(saved.getProjectId(), saved.getArtistId()).ifPresent(pa -> {
                if (!Set.of("SELECTED", "OFFER_SENT", "OFFER_ACCEPTED", "CONTRACT_SIGNED", "CONFIRMED").contains(pa.getStatus().toUpperCase(Locale.ROOT))) {
                    pa.setStatus("RESCHEDULED");
                    pa.setUpdatedAt(LocalDateTime.now());
                    appRepo.save(pa);
                }
            });
        }

        String candidateDecision = str(body.get("candidateDecision"), "").toUpperCase(Locale.ROOT);
        if (!candidateDecision.isBlank() && project != null && artist != null) {
            ProjectApplication pa = (saved.getApplicationId() != null
                    ? appRepo.findById(saved.getApplicationId())
                    : appRepo.findFirstByProjectIdAndArtistIdOrderByIdDesc(saved.getProjectId(), saved.getArtistId()))
                    .orElseGet(() -> {
                        ProjectApplication npa = new ProjectApplication();
                        npa.setProjectId(saved.getProjectId());
                        npa.setArtistId(saved.getArtistId());
                        npa.setRoleName(saved.getRoleName() != null ? saved.getRoleName() : project.getTargetCategory());
                        npa.setStatus("APPLIED");
                        npa.setAppliedAt(LocalDateTime.now());
                        return npa;
                    });
            boolean allowUnlock = Boolean.parseBoolean(String.valueOf(body.getOrDefault("allowUnlock", false)));
            String existingSt = pa.getStatus() == null ? "" : pa.getStatus().trim().toUpperCase(Locale.ROOT);
            Set<String> lockedStatuses = Set.of("SELECTED", "OFFER_SENT", "OFFER_ACCEPTED", "CONTRACT_SIGNED", "CONFIRMED");
            Set<String> preLockDecisions = Set.of("BACKUP", "SHORTLISTED", "APPLIED", "UNDER_REVIEW", "INVITED", "AUDITION_INVITED");
            if (pa.getId() != null && lockedStatuses.contains(existingSt) && preLockDecisions.contains(candidateDecision) && !allowUnlock) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                        "error", "Candidate is already Cast / Locked (" + existingSt + "). Unlock explicitly before moving back to Shortlisted or Backup."
                ));
            }
            if ("BACKUP".equals(candidateDecision)) {
                pa.setStatus("SHORTLISTED");
                pa.setBackupCandidate(true);
            } else {
                pa.setStatus(candidateDecision);
                if ("SELECTED".equals(candidateDecision) || "REJECTED".equals(candidateDecision)) {
                    pa.setBackupCandidate(false);
                }
            }
            if (saved.getRating() != null) pa.setRating(saved.getRating());
            if (body.containsKey("assignedRole") && !str(body.get("assignedRole"), "").isBlank()) {
                pa.setAssignedRole(str(body.get("assignedRole"), pa.getRoleName()));
            } else if (pa.getAssignedRole() == null || pa.getAssignedRole().isBlank()) {
                pa.setAssignedRole(saved.getRoleName());
            }
            if (saved.getFeedback() != null && (pa.getInternalComment() == null || pa.getInternalComment().isBlank())) {
                pa.setInternalComment(saved.getFeedback());
            }
            pa.setUpdatedAt(LocalDateTime.now());
            ProjectApplication updatedApp = appRepo.save(pa);
            if (saved.getApplicationId() == null) {
                saved.setApplicationId(updatedApp.getId());
                auditionRepo.save(saved);
            }
            notificationService.notifyActor(artist,
                    "Post-Audition Decision: " + project.getProjectTitle(),
                    company.getCompanyName() + " marked your audition for '"
                            + (updatedApp.getAssignedRole() != null ? updatedApp.getAssignedRole() : saved.getRoleName())
                            + "' as " + ("BACKUP".equals(candidateDecision) ? "BACKUP_SHORTLISTED" : updatedApp.getStatus()) + ".",
                    "APPLICATION_" + updatedApp.getStatus(),
                    updatedApp.getId());
        }

        if (artist != null) {
            if ("RESCHEDULED".equalsIgnoreCase(saved.getStatus()) || "CANCELLED".equalsIgnoreCase(saved.getStatus())) {
                notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                        "Audition " + saved.getStatus(),
                        artist.getFullName() + " audition (" + (project != null ? project.getProjectTitle() : "Project")
                                + ") marked " + saved.getStatus() + " for " + saved.getAuditionDate() + " " + saved.getAuditionTime() + ".");
            }
            if (saved.getStatus() != null && !saved.getStatus().equalsIgnoreCase(prevStatus) || saved.getRating() != null) {
                String note = saved.isShareEvaluationWithActor() && saved.getRating() != null
                        ? "Score: " + saved.getRating() + "/5" + (saved.getFeedback() != null ? " — " + saved.getFeedback() : "")
                        : "Date: " + saved.getAuditionDate() + " at " + saved.getAuditionTime();
                notificationService.notifyActor(artist,
                        "Audition " + saved.getStatus() + ": " + (project != null ? project.getProjectTitle() : "Project"),
                        company.getCompanyName() + " updated your audition (" + saved.getStatus() + "). " + note,
                        "AUDITION_" + saved.getStatus(),
                        saved.getId());
            }
        }
        return ResponseEntity.ok(toAuditionMap(saved, project, artist));
    }

    @DeleteMapping("/auditions/{id}")
    public ResponseEntity<?> deleteAudition(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "SCHEDULE_AUDITIONS");
        AuditionSchedule au = auditionRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Audition not found"));
        authHelper.requireProjectAccess(session, au.getProjectId());
        auditionRepo.delete(au);
        return ResponseEntity.ok(Map.of("message", "Audition schedule deleted"));
    }

    // ==================== 2. COMPARE & SELECTION PIPELINE ====================

    @GetMapping("/compare")
    public ResponseEntity<?> compareArtists(
            @RequestParam(value = "artistIds", required = false) String artistIds,
            @RequestParam(value = "professionalType", required = false, defaultValue = "ALL") String professionalType,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        authHelper.requireTeamPermission(session, "SHORTLIST_ARTISTS", "VIEW_APPLICATIONS");
        Set<Long> unlockedIds = getUnlockedContactIds(company.getId());
        Set<Long> savedIds = getSavedArtistIds(company.getId());
        Map<String, UserRole> roleByEmail = profTypeHelper.loadRoleByEmail();
        List<CastingProject> projects = authHelper.filterProjectsForSession(
                projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId()), session);
        List<Long> projectIds = projects.stream().map(CastingProject::getId).toList();
        List<ProjectApplication> companyApps = projectIds.isEmpty() ? List.of() : appRepo.findByProjectIdInOrderByAppliedAtDesc(projectIds);
        List<AuditionSchedule> companyAuditions = auditionRepo.findByCompanyIdOrderByAuditionDateAscIdDesc(company.getId());

        List<Long> requestedIds = (artistIds == null || artistIds.isBlank()) ? List.of() :
                Arrays.stream(artistIds.split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .map(Long::valueOf)
                        .limit(4)
                        .toList();

        List<ArtistProfile> selectedArtists;
        if (!requestedIds.isEmpty()) {
            selectedArtists = requestedIds.stream()
                    .map(artistRepo::findById)
                    .filter(Optional::isPresent)
                    .map(Optional::get)
                    .filter(a -> profTypeHelper.matchesFilter(a, roleByEmail, professionalType))
                    .toList();
        } else {
            selectedArtists = artistRepo.findAll().stream()
                    .filter(a -> profTypeHelper.matchesFilter(a, roleByEmail, professionalType))
                    .limit(3)
                    .toList();
        }

        List<Map<String, Object>> comparisonCards = selectedArtists.stream().map(a -> {
            List<ProjectApplication> artistApps = companyApps.stream().filter(pa -> a.getId().equals(pa.getArtistId())).toList();
            List<AuditionSchedule> artistAuds = companyAuditions.stream().filter(au -> a.getId().equals(au.getArtistId())).toList();

            List<Integer> ratings = new ArrayList<>();
            artistApps.forEach(pa -> { if (pa.getRating() != null) ratings.add(pa.getRating()); });
            artistAuds.forEach(au -> { if (au.getRating() != null) ratings.add(au.getRating()); });
            Double avgRating = ratings.isEmpty() ? null :
                    Math.round(ratings.stream().mapToInt(Integer::intValue).average().orElse(0.0) * 10.0) / 10.0;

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
            m.put("skills", a.getSkills());
            m.put("bio", a.getBio());
            m.put("avatarUrl", a.getAvatarUrl());
            m.put("portfolioUrl", a.getPortfolioUrl());
            m.put("hasVideo", a.isHasVideo());
            m.put("videoTitle", a.getVideoTitle());
            m.put("videoUrl", a.getVideoUrl());
            m.put("showcaseBadge", a.isShowcaseBadge());
            m.put("platinumTier", a.isPlatinumTier());
            m.put("featuredTier", a.isFeaturedTier());
            m.put("profileVerified", a.isProfileVerified());
            m.put("verificationStatus", a.getVerificationStatus());
            m.put("viewsCount", a.getViewsCount());
            m.put("applicationsCount", artistApps.size());
            m.put("auditionsCount", artistAuds.size());
            m.put("avgRating", avgRating);
            m.put("latestStatus", artistApps.isEmpty() ? "NOT_APPLIED" : artistApps.get(0).getStatus());
            m.put("contactUnlocked", unlockedIds.contains(a.getId()));
            m.put("saved", savedIds.contains(a.getId()));
            m.put("email", unlockedIds.contains(a.getId()) ? a.getEmail() : maskEmail(a.getEmail()));
            m.put("phone", unlockedIds.contains(a.getId()) ? a.getPhone() : maskPhone(a.getPhone()));
            return m;
        }).toList();

        List<Map<String, Object>> availableArtists = artistRepo.findAll().stream()
                .filter(a -> profTypeHelper.matchesFilter(a, roleByEmail, professionalType))
                .map(a -> toCompactArtist(a, roleByEmail))
                .toList();
        if (!activePass) {
            comparisonCards = comparisonCards.stream().map(authHelper::redactLockedTalentMap).toList();
            availableArtists = availableArtists.stream().map(authHelper::redactLockedTalentMap).toList();
        }
        return ResponseEntity.ok(Map.of(
                "hasActivePass", activePass,
                "compared", comparisonCards,
                "availableArtists", availableArtists
        ));
    }

    @GetMapping("/selection/summary")
    public ResponseEntity<?> getSelectionSummary(
            @RequestParam(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "professionalType", required = false, defaultValue = "ALL") String professionalType,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        authHelper.requireTeamPermission(session, "SHORTLIST_ARTISTS", "VIEW_APPLICATIONS");
        if (projectId != null) {
            authHelper.requireProjectAccess(session, projectId);
        }
        List<CastingProject> projects = authHelper.filterProjectsForSession(
                projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId()), session);
        Map<Long, CastingProject> projectById = projects.stream()
                .collect(Collectors.toMap(CastingProject::getId, p -> p));
        Map<Long, ArtistProfile> artistById = artistRepo.findAll().stream()
                .collect(Collectors.toMap(ArtistProfile::getId, a -> a));
        Map<String, UserRole> roleByEmail = profTypeHelper.loadRoleByEmail();
        Set<Long> unlockedIds = getUnlockedContactIds(company.getId());
        Set<Long> savedIds = getSavedArtistIds(company.getId());

        List<Long> targetProjectIds = (projectId != null)
                ? (projectById.containsKey(projectId) ? List.of(projectId) : List.of())
                : projects.stream().map(CastingProject::getId).toList();

        List<ProjectApplication> apps = targetProjectIds.isEmpty() ? List.of() : appRepo.findByProjectIdInOrderByAppliedAtDesc(targetProjectIds);
        List<AuditionSchedule> auds = auditionRepo.findByCompanyIdOrderByAuditionDateAscIdDesc(company.getId());

        List<Map<String, Object>> shortlisted = new ArrayList<>();
        List<Map<String, Object>> auditionCompleted = new ArrayList<>();
        List<Map<String, Object>> selected = new ArrayList<>();
        List<Map<String, Object>> confirmed = new ArrayList<>();
        List<Map<String, Object>> backups = new ArrayList<>();
        List<Map<String, Object>> invited = new ArrayList<>();
        List<Map<String, Object>> rejected = new ArrayList<>();

        Map<Long, ActorOffer> offerByAppId = offerRepo.findByCompanyIdOrderByIdDesc(company.getId()).stream()
                .collect(Collectors.toMap(ActorOffer::getApplicationId, o -> o, (a, b) -> a));

        Set<String> lockedProjectArtists = new HashSet<>();
        Set<String> lockedStatuses = Set.of("SELECTED", "OFFER_SENT", "OFFER_ACCEPTED", "CONTRACT_SIGNED", "CONFIRMED");
        for (ProjectApplication pa : apps) {
            if (pa.getStatus() != null && lockedStatuses.contains(pa.getStatus().trim().toUpperCase(Locale.ROOT))) {
                lockedProjectArtists.add(pa.getProjectId() + ":" + pa.getArtistId());
            }
        }

        for (ProjectApplication pa : apps) {
            ArtistProfile a = artistById.get(pa.getArtistId());
            CastingProject p = projectById.get(pa.getProjectId());
            if (a == null || p == null || !profTypeHelper.matchesFilter(a, roleByEmail, professionalType)) continue;

            AuditionSchedule latestAud = auds.stream()
                    .filter(au -> p.getId().equals(au.getProjectId()) && a.getId().equals(au.getArtistId()))
                    .findFirst().orElse(null);
            ActorOffer offer = offerByAppId.get(pa.getId());

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("applicationId", pa.getId());
            item.put("projectId", p.getId());
            item.put("projectTitle", p.getProjectTitle());
            item.put("roleName", pa.getRoleName());
            item.put("assignedRole", pa.getAssignedRole() != null ? pa.getAssignedRole() : pa.getRoleName());
            item.put("status", pa.getStatus());
            item.put("rating", pa.getRating());
            item.put("internalComment", pa.getInternalComment());
            item.put("backupCandidate", pa.isBackupCandidate());
            item.put("auditionVideoUrl", pa.getAuditionVideoUrl());
            item.put("auditionDate", latestAud != null ? latestAud.getAuditionDate() : null);
            item.put("auditionStatus", latestAud != null ? latestAud.getStatus() : null);
            item.put("offerId", offer != null ? offer.getId() : null);
            item.put("offerStatus", offer != null ? offer.getStatus() : null);
            item.put("appliedAt", pa.getAppliedAt());
            item.put("artistId", a.getId());
            item.put("artistName", a.getFullName());
            item.put("artistCategory", a.getCategory());
            item.put("professionalType", profTypeHelper.resolveType(a, roleByEmail));
            item.put("artistCity", a.getCity());
            item.put("artistAge", a.getAge());
            item.put("artistGender", a.getGender());
            item.put("artistAvatar", a.getAvatarUrl());
            item.put("artistVideoUrl", a.getVideoUrl());
            item.put("profileVerified", a.isProfileVerified());
            item.put("contactUnlocked", unlockedIds.contains(a.getId()));
            item.put("saved", savedIds.contains(a.getId()));

            if (pa.isBackupCandidate()) {
                backups.add(item);
            }
            String st = pa.getStatus() == null ? "" : pa.getStatus().toUpperCase(Locale.ROOT);
            boolean isStaleUnassignedDuplicate = pa.getActingRequirementId() == null
                    && lockedProjectArtists.contains(p.getId() + ":" + a.getId())
                    && !lockedStatuses.contains(st)
                    && !"REJECTED".equals(st)
                    && !"OFFER_DECLINED".equals(st);
            if (isStaleUnassignedDuplicate) {
                continue;
            }
            switch (st) {
                case "CONFIRMED" -> confirmed.add(item);
                case "SELECTED", "OFFER_SENT", "OFFER_ACCEPTED", "CONTRACT_SIGNED" -> { if (!pa.isBackupCandidate()) selected.add(item); }
                case "AUDITION_COMPLETED" -> auditionCompleted.add(item);
                case "SHORTLISTED" -> shortlisted.add(item);
                case "INVITED", "AUDITION_INVITED", "RESCHEDULED" -> invited.add(item);
                case "REJECTED", "OFFER_DECLINED" -> rejected.add(item);
                default -> { }
            }
        }

        if (!activePass) {
            shortlisted.forEach(authHelper::redactLockedTalentMap);
            auditionCompleted.forEach(authHelper::redactLockedTalentMap);
            selected.forEach(authHelper::redactLockedTalentMap);
            confirmed.forEach(authHelper::redactLockedTalentMap);
            backups.forEach(authHelper::redactLockedTalentMap);
            invited.forEach(authHelper::redactLockedTalentMap);
            rejected.forEach(authHelper::redactLockedTalentMap);
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("hasActivePass", activePass);
        summary.put("projects", projects.stream().map(this::toCompactProject).toList());
        summary.put("shortlisted", shortlisted);
        summary.put("auditionCompleted", auditionCompleted);
        summary.put("selected", selected);
        summary.put("confirmed", confirmed);
        summary.put("backups", backups);
        summary.put("invited", invited);
        summary.put("rejected", rejected);
        return ResponseEntity.ok(summary);
    }

    // ==================== 3. COMMUNICATION & NOTIFICATIONS ====================

    @GetMapping("/messages")
    public ResponseEntity<?> listMessages(
            @RequestParam(value = "channel", required = false, defaultValue = "ALL") String channel,
            @RequestParam(value = "artistId", required = false) Long artistId,
            @RequestParam(value = "projectId", required = false) Long projectId,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        Map<Long, ArtistProfile> artistById = artistRepo.findAll().stream()
                .collect(Collectors.toMap(ArtistProfile::getId, a -> a));
        Map<Long, CastingProject> projectById = projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId())
                .stream().collect(Collectors.toMap(CastingProject::getId, p -> p));

        List<CommunicationMessage> raw = artistId != null
                ? messageRepo.findByCompanyIdAndArtistIdOrderBySentAtDesc(company.getId(), artistId)
                : messageRepo.findByCompanyIdOrderBySentAtDesc(company.getId());

        List<Map<String, Object>> messages = raw.stream()
                .filter(m -> projectId == null || projectId.equals(m.getProjectId()))
                .filter(m -> "ALL".equalsIgnoreCase(channel) || channel.equalsIgnoreCase(m.getChannel()))
                .map(m -> {
                    ArtistProfile a = artistById.get(m.getArtistId());
                    CastingProject p = m.getProjectId() != null ? projectById.get(m.getProjectId()) : null;
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", m.getId());
                    row.put("artistId", m.getArtistId());
                    row.put("artistName", a != null ? a.getFullName() : "Artist #" + m.getArtistId());
                    row.put("artistCategory", a != null ? a.getCategory() : "");
                    row.put("artistAvatar", a != null ? a.getAvatarUrl() : "/assets/images/cat-actor.jpg");
                    row.put("projectId", m.getProjectId());
                    row.put("projectTitle", p != null ? p.getProjectTitle() : "General Inquiry");
                    row.put("channel", m.getChannel());
                    row.put("subject", m.getSubject());
                    row.put("messageBody", m.getMessageBody());
                    row.put("senderName", m.getSenderName());
                    row.put("senderRole", m.getSenderRole() != null ? m.getSenderRole() : "CASTING");
                    row.put("attachmentUrl", m.getAttachmentUrl());
                    row.put("attachmentName", m.getAttachmentName());
                    row.put("readByRecipient", m.isReadByRecipient());
                    row.put("sentAt", m.getSentAt());
                    return row;
                }).toList();

        long unreadNotifs = notificationRepo.countByCompanyIdAndReadFlagFalse(company.getId());
        List<Map<String, Object>> msgArtists = artistRepo.findAll().stream().map(this::toCompactArtist).toList();
        if (!activePass) {
            messages = messages.stream().map(m -> {
                authHelper.redactLockedTalentMap(m);
                m.put("messageBody", "Take a subscription pass to view message content.");
                m.put("attachmentUrl", null);
                return m;
            }).toList();
            msgArtists = msgArtists.stream().map(authHelper::redactLockedTalentMap).toList();
        }
        return ResponseEntity.ok(Map.of(
                "hasActivePass", activePass,
                "messages", messages,
                "unreadNotifications", unreadNotifs,
                "notifications", notificationRepo.findByCompanyIdOrderByCreatedAtDesc(company.getId()).stream().limit(20).toList(),
                "artists", msgArtists,
                "projects", projectById.values().stream().map(this::toCompactProject).toList()
        ));
    }

    @PostMapping("/messages")
    public ResponseEntity<?> sendMessage(@RequestBody Map<String, Object> body, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        Long artistId = parseLong(body.get("artistId"));
        if (artistId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Artist is required."));
        }
        ArtistProfile artist = artistRepo.findById(artistId)
                .orElseThrow(() -> new IllegalArgumentException("Artist not found"));

        Long projectId = parseLong(body.get("projectId"));
        if (projectId != null) {
            projectRepo.findByIdAndCompanyId(projectId, company.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        }

        String channel = str(body.get("channel"), "PORTAL_MESSAGE").toUpperCase(Locale.ROOT);
        String subject = str(body.get("subject"), "");
        String msgBody = str(body.get("messageBody"), "");
        if (subject.isBlank() || msgBody.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Subject and message body are required."));
        }

        CommunicationMessage m = new CommunicationMessage();
        m.setCompanyId(company.getId());
        m.setArtistId(artist.getId());
        m.setProjectId(projectId);
        m.setChannel(channel);
        m.setSubject(subject);
        m.setMessageBody(msgBody);
        m.setSenderName(company.getRepresentativeName() + " (" + company.getCompanyName() + ")");
        m.setSenderRole("CASTING");
        m.setAttachmentUrl(str(body.get("attachmentUrl"), null));
        m.setAttachmentName(str(body.get("attachmentName"), null));
        m.setSentAt(LocalDateTime.now());
        CommunicationMessage saved = messageRepo.save(m);

        notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                "Message Sent to " + artist.getFullName(),
                "[" + channel + "] " + subject);
        notificationService.notifyActor(artist,
                "Message from " + company.getCompanyName() + ": " + subject,
                msgBody,
                channel,
                saved.getId());

        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PostMapping(value = "/messages/attachment", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadMessageAttachment(@RequestParam("file") MultipartFile file, HttpSession session) {
        authHelper.requirePaidDashboardCompany(session);
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Attachment file is required."));
        }
        String url = fileStorage.store(file, "docs");
        return ResponseEntity.ok(Map.of(
                "url", url,
                "fileName", file.getOriginalFilename() != null ? file.getOriginalFilename() : "attachment"
        ));
    }

    // ==================== 4. REPORTS & ANALYTICS (JSON / EXCEL / PDF) ====================

    @GetMapping("/reports")
    public ResponseEntity<?> getReportsAnalytics(HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        Map<String, Object> payload = buildAnalyticsPayload(company);
        if (!authHelper.hasActivePass(company) && payload.get("selectionReport") instanceof List<?> selList) {
            selList.forEach(item -> {
                if (item instanceof Map<?, ?>) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> map = (Map<String, Object>) item;
                    authHelper.redactLockedTalentMap(map);
                }
            });
        }
        return ResponseEntity.ok(payload);
    }

    @GetMapping("/reports/export-excel")
    public ResponseEntity<byte[]> exportReportsExcel(HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        Map<String, Object> report = buildAnalyticsPayload(company);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> projectRows = (List<Map<String, Object>>) report.get("projectReport");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> selectionRows = (List<Map<String, Object>>) report.get("selectionReport");
        @SuppressWarnings("unchecked")
        Map<String, Object> actorRep = (Map<String, Object>) report.get("actorReport");
        @SuppressWarnings("unchecked")
        Map<String, Object> audRep = (Map<String, Object>) report.get("auditionReport");
        @SuppressWarnings("unchecked")
        Map<String, Object> finRep = (Map<String, Object>) report.get("financialSummary");

        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("ENTERTAINMENT WORLD - CASTING ANALYTICS REPORT\t").append(cleanCell(company.getCompanyName())).append('\n');
        sb.append("Generated On\t").append(LocalDate.now()).append('\n').append('\n');

        sb.append("ACTOR DATABASE SUMMARY\n");
        sb.append("Total Registered Actors\tVerified Actors\tPending Verification\tWith Video Showreel\n");
        sb.append(actorRep.get("totalActors")).append('\t')
          .append(actorRep.get("verifiedActors")).append('\t')
          .append(actorRep.get("pendingVerification")).append('\t')
          .append(actorRep.get("withVideo")).append('\n').append('\n');

        sb.append("PROJECT-WISE APPLICATION REPORT\n");
        sb.append("Project Title\tStatus\tCategory\tTotal Applications\tApplied\tShortlisted\tInvited\tSelected\tBackups\tRejected\n");
        for (Map<String, Object> pr : projectRows) {
            sb.append(cleanCell(String.valueOf(pr.get("projectTitle")))).append('\t')
              .append(cleanCell(String.valueOf(pr.get("status")))).append('\t')
              .append(cleanCell(String.valueOf(pr.get("targetCategory")))).append('\t')
              .append(pr.get("totalApplications")).append('\t')
              .append(pr.get("applied")).append('\t')
              .append(pr.get("shortlisted")).append('\t')
              .append(pr.get("invited")).append('\t')
              .append(pr.get("selected")).append('\t')
              .append(pr.get("backups")).append('\t')
              .append(pr.get("rejected")).append('\n');
        }
        sb.append('\n');

        sb.append("AUDITION STATISTICS\n");
        sb.append("Total Auditions\tScheduled\tCompleted\tCancelled\tOnline\tOffline\tAverage Rating\n");
        sb.append(audRep.get("total")).append('\t')
          .append(audRep.get("scheduled")).append('\t')
          .append(audRep.get("completed")).append('\t')
          .append(audRep.get("cancelled")).append('\t')
          .append(audRep.get("online")).append('\t')
          .append(audRep.get("offline")).append('\t')
          .append(audRep.get("averageRating")).append('\n').append('\n');

        sb.append("ACTOR SELECTION & BACKUP REPORT\n");
        sb.append("Artist Name\tProject Title\tAssigned Role\tStatus\tBackup Candidate\tRating\n");
        for (Map<String, Object> sel : selectionRows) {
            sb.append(cleanCell(String.valueOf(sel.get("artistName")))).append('\t')
              .append(cleanCell(String.valueOf(sel.get("projectTitle")))).append('\t')
              .append(cleanCell(String.valueOf(sel.get("assignedRole")))).append('\t')
              .append(cleanCell(String.valueOf(sel.get("status")))).append('\t')
              .append(Boolean.TRUE.equals(sel.get("backupCandidate")) ? "Yes" : "No").append('\t')
              .append(sel.get("rating") != null ? sel.get("rating") : "-").append('\n');
        }
        sb.append('\n');

        sb.append("FINANCIAL SUMMARY\n");
        sb.append("Subscription Paid (INR)\tExpenses Paid (INR)\tExpenses Pending (INR)\tActive Contracts\tCommitted Contracts (INR)\n");
        sb.append(finRep.get("subscriptionPaidInr")).append('\t')
          .append(finRep.get("expensesPaidInr")).append('\t')
          .append(finRep.get("expensesPendingInr")).append('\t')
          .append(finRep.get("activeContractsCount")).append('\t')
          .append(finRep.get("committedCompensationInr")).append('\n');

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"entertainment-world-casting-report.xls\"")
                .contentType(MediaType.parseMediaType("application/vnd.ms-excel; charset=UTF-8"))
                .body(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/reports/export-pdf")
    public ResponseEntity<byte[]> exportReportsPdf(HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        Map<String, Object> report = buildAnalyticsPayload(company);
        @SuppressWarnings("unchecked")
        Map<String, Object> actorRep = (Map<String, Object>) report.get("actorReport");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> projectRows = (List<Map<String, Object>>) report.get("projectReport");
        @SuppressWarnings("unchecked")
        Map<String, Object> audRep = (Map<String, Object>) report.get("auditionReport");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> selectionRows = (List<Map<String, Object>>) report.get("selectionReport");
        @SuppressWarnings("unchecked")
        Map<String, Object> finRep = (Map<String, Object>) report.get("financialSummary");

        List<SimplePdfExportService.PdfSection> sections = new ArrayList<>();
        sections.add(new SimplePdfExportService.PdfSection("1. Actor Registration Report", List.of(
                "Total Registered Actors: " + actorRep.get("totalActors")
                        + " | Verified: " + actorRep.get("verifiedActors")
                        + " | Pending Verification: " + actorRep.get("pendingVerification"),
                "Profiles with Self-Tape / Showreel Videos: " + actorRep.get("withVideo")
        )));

        List<String> projectLines = new ArrayList<>();
        for (Map<String, Object> pr : projectRows) {
            projectLines.add(pr.get("projectTitle") + " [" + pr.get("status") + "] - Total: "
                    + pr.get("totalApplications") + ", Shortlisted: " + pr.get("shortlisted")
                    + ", Invited: " + pr.get("invited") + ", Selected: " + pr.get("selected")
                    + ", Rejected: " + pr.get("rejected"));
        }
        if (projectLines.isEmpty()) projectLines.add("No casting projects created yet.");
        sections.add(new SimplePdfExportService.PdfSection("2. Project-Wise Application Report", projectLines));

        sections.add(new SimplePdfExportService.PdfSection("3. Audition Statistics", List.of(
                "Total Scheduled: " + audRep.get("total")
                        + " | Upcoming/Scheduled: " + audRep.get("scheduled")
                        + " | Completed: " + audRep.get("completed")
                        + " | Cancelled: " + audRep.get("cancelled"),
                "Mode Breakdown - Online: " + audRep.get("online") + ", Offline: " + audRep.get("offline")
                        + " | Average Panel Rating: " + audRep.get("averageRating") + " / 5"
        )));

        List<String> selectionLines = new ArrayList<>();
        for (Map<String, Object> sel : selectionRows) {
            selectionLines.add(sel.get("artistName") + " -> " + sel.get("projectTitle")
                    + " (" + sel.get("assignedRole") + ") | Status: " + sel.get("status")
                    + (Boolean.TRUE.equals(sel.get("backupCandidate")) ? " [BACKUP]" : "")
                    + (sel.get("rating") != null ? " | Rating: " + sel.get("rating") + "/5" : ""));
        }
        if (selectionLines.isEmpty()) selectionLines.add("No final selections or backup candidates marked yet.");
        sections.add(new SimplePdfExportService.PdfSection("4. Actor Selection & Backup Report", selectionLines));

        sections.add(new SimplePdfExportService.PdfSection("5. Contracts & Financial Summary", List.of(
                "Subscription Spend: Rs. " + finRep.get("subscriptionPaidInr")
                        + " | Production Expenses Paid: Rs. " + finRep.get("expensesPaidInr")
                        + " | Pending Payouts: Rs. " + finRep.get("expensesPendingInr"),
                "Active / Signed Contracts: " + finRep.get("activeContractsCount")
                        + " | Total Committed Compensation: Rs. " + finRep.get("committedCompensationInr")
        )));

        byte[] pdfBytes = pdfExportService.buildReportPdf(
                "Entertainment World - Casting Company Report",
                company.getCompanyName() + " (" + company.getCity() + ") | Generated " + LocalDate.now(),
                sections
        );

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"entertainment-world-casting-report.pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

    // ==================== 5. TEAM MANAGEMENT ====================

    @GetMapping("/team")
    public ResponseEntity<?> listTeam(HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        List<CastingTeamMember> members = teamRepo.findByCompanyIdOrderByIdDesc(company.getId());
        List<CastingProject> projects = projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId());
        return ResponseEntity.ok(Map.of(
                "members", members.stream().map(authHelper::toSafeTeamMemberMap).toList(),
                "projects", projects.stream().map(this::toCompactProject).toList()
        ));
    }

    @PostMapping("/team")
    public ResponseEntity<?> addTeamMember(@RequestBody Map<String, Object> body, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        String fullName = str(body.get("fullName"), "");
        String email = str(body.get("email"), "").toLowerCase(Locale.ROOT);
        String loginId = str(body.get("loginId"), "").toLowerCase(Locale.ROOT);
        if (loginId.isBlank()) {
            loginId = email;
        }
        String rawPassword = str(body.get("password"), "");
        if (fullName.isBlank() || email.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Full name and email are required."));
        }
        if (rawPassword.length() < 6) {
            return ResponseEntity.badRequest().body(Map.of("error", "Login password must be at least 6 characters."));
        }
        if (hasDuplicateTeamLoginId(loginId, null)
                || (company.getCompanyEmail() != null && loginId.equalsIgnoreCase(company.getCompanyEmail()))) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "That Login ID is already in use. Choose a different Login ID or email."));
        }

        CastingTeamMember tm = new CastingTeamMember();
        tm.setCompanyId(company.getId());
        tm.setFullName(fullName);
        tm.setEmail(email);
        tm.setLoginId(loginId);
        tm.setPasswordHash(passwordService.hash(rawPassword));
        tm.setPhone(str(body.get("phone"), null));
        tm.setRoleTitle(str(body.get("roleTitle"), "Casting Coordinator"));
        tm.setPermissionsJson(str(body.get("permissionsJson"), "VIEW_APPLICATIONS,SHORTLIST_ARTISTS,SCHEDULE_AUDITIONS"));
        tm.setActive(true);
        tm.setAddedAt(LocalDateTime.now());
        assignProjectLinks(tm, str(body.get("assignedProjectIds"), ""), company.getId());
        CastingTeamMember saved = teamRepo.save(tm);

        notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                "Team Member Added", saved.getFullName() + " joined as " + saved.getRoleTitle() + " (Login ID: " + saved.getLoginId() + ").");
        return ResponseEntity.status(HttpStatus.CREATED).body(authHelper.toSafeTeamMemberMap(saved));
    }

    @PutMapping("/team/{id}")
    public ResponseEntity<?> updateTeamMember(@PathVariable("id") Long id,
                                              @RequestBody Map<String, Object> body,
                                              HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        CastingTeamMember tm = teamRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Team member not found"));
        if (body.containsKey("fullName")) tm.setFullName(str(body.get("fullName"), tm.getFullName()));
        if (body.containsKey("email")) tm.setEmail(str(body.get("email"), tm.getEmail()).toLowerCase(Locale.ROOT));
        if (body.containsKey("loginId")) {
            String nextLoginId = str(body.get("loginId"), "").toLowerCase(Locale.ROOT);
            if (nextLoginId.isBlank()) {
                nextLoginId = tm.getEmail() != null ? tm.getEmail().toLowerCase(Locale.ROOT) : "";
            }
            if (!nextLoginId.isBlank() && (hasDuplicateTeamLoginId(nextLoginId, tm.getId())
                    || (company.getCompanyEmail() != null && nextLoginId.equalsIgnoreCase(company.getCompanyEmail())))) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", "That Login ID is already in use. Choose a different Login ID."));
            }
            tm.setLoginId(nextLoginId);
        } else if (tm.getLoginId() == null || tm.getLoginId().isBlank()) {
            tm.setLoginId(tm.getEmail() != null ? tm.getEmail().toLowerCase(Locale.ROOT) : null);
        }
        if (body.containsKey("password")) {
            String newPassword = str(body.get("password"), "");
            if (!newPassword.isBlank()) {
                if (newPassword.length() < 6) {
                    return ResponseEntity.badRequest().body(Map.of("error", "Login password must be at least 6 characters."));
                }
                tm.setPasswordHash(passwordService.hash(newPassword));
            }
        }
        if (body.containsKey("phone")) tm.setPhone(str(body.get("phone"), tm.getPhone()));
        if (body.containsKey("roleTitle")) tm.setRoleTitle(str(body.get("roleTitle"), tm.getRoleTitle()));
        if (body.containsKey("permissionsJson")) tm.setPermissionsJson(str(body.get("permissionsJson"), tm.getPermissionsJson()));
        if (body.containsKey("active")) tm.setActive(Boolean.parseBoolean(String.valueOf(body.get("active"))));
        if (body.containsKey("assignedProjectIds")) {
            assignProjectLinks(tm, str(body.get("assignedProjectIds"), ""), company.getId());
        }
        return ResponseEntity.ok(authHelper.toSafeTeamMemberMap(teamRepo.save(tm)));
    }

    private boolean hasDuplicateTeamLoginId(String loginId, Long ignoreId) {
        if (loginId == null || loginId.isBlank()) return false;
        return teamRepo.findAllByLoginIdIgnoreCase(loginId).stream()
                .anyMatch(existing -> ignoreId == null || !existing.getId().equals(ignoreId));
    }

    @DeleteMapping("/team/{id}")
    public ResponseEntity<?> deleteTeamMember(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        CastingTeamMember tm = teamRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Team member not found"));
        teamRepo.delete(tm);
        return ResponseEntity.ok(Map.of("message", "Team member removed"));
    }

    // ==================== 6. CONTRACT MANAGEMENT ====================

    @GetMapping("/contracts")
    public ResponseEntity<?> listContracts(HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        authHelper.requireTeamPermission(session, "MANAGE_CONTRACTS");
        Map<Long, CastingProject> projectById = authHelper.filterProjectsForSession(
                        projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId()), session)
                .stream().collect(Collectors.toMap(CastingProject::getId, p -> p));
        Map<Long, ArtistProfile> artistById = artistRepo.findAll()
                .stream().collect(Collectors.toMap(ArtistProfile::getId, a -> a));

        List<Map<String, Object>> list = contractRepo.findByCompanyIdOrderByIdDesc(company.getId())
                .stream()
                .filter(c -> projectById.containsKey(c.getProjectId()))
                .map(c -> toContractMap(c, projectById.get(c.getProjectId()), artistById.get(c.getArtistId())))
                .toList();

        List<Map<String, Object>> contractArtists = artistById.values().stream().map(this::toCompactArtist).toList();
        if (!activePass) {
            list = list.stream().map(authHelper::redactLockedTalentMap).toList();
            contractArtists = contractArtists.stream().map(authHelper::redactLockedTalentMap).toList();
        }

        return ResponseEntity.ok(Map.of(
                "hasActivePass", activePass,
                "contracts", list,
                "projects", projectById.values().stream().map(this::toCompactProject).toList(),
                "artists", contractArtists
        ));
    }

    @PostMapping(value = "/contracts", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> createContractJson(@RequestBody Map<String, Object> body, HttpSession session) {
        return createContractInternal(
                parseLong(body.get("projectId")),
                parseLong(body.get("artistId")),
                str(body.get("roleName"), null),
                str(body.get("contractTitle"), ""),
                parseDecimal(body.get("compensationAmount"), new BigDecimal("50000")),
                str(body.get("paymentTerms"), "50% advance, 50% on wrap"),
                str(body.get("contractStatus"), "DRAFT"),
                parseDate(body.get("startDate"), LocalDate.now()),
                parseDate(body.get("endDate"), LocalDate.now().plusMonths(1)),
                str(body.get("notes"), null),
                str(body.get("shootingDates"), null),
                str(body.get("selectedShootingDates"), null),
                str(body.get("workingConditions"), null),
                null,
                session
        );
    }

    @PostMapping(value = "/contracts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> createContractMultipart(
            @RequestParam("projectId") Long projectId,
            @RequestParam("artistId") Long artistId,
            @RequestParam(value = "roleName", required = false) String roleName,
            @RequestParam("contractTitle") String contractTitle,
            @RequestParam(value = "compensationAmount", required = false) String compensationAmount,
            @RequestParam(value = "paymentTerms", required = false) String paymentTerms,
            @RequestParam(value = "contractStatus", required = false, defaultValue = "DRAFT") String contractStatus,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "notes", required = false) String notes,
            @RequestParam(value = "shootingDates", required = false) String shootingDates,
            @RequestParam(value = "selectedShootingDates", required = false) String selectedShootingDates,
            @RequestParam(value = "workingConditions", required = false) String workingConditions,
            @RequestParam(value = "document", required = false) MultipartFile document,
            HttpSession session
    ) {
        return createContractInternal(
                projectId,
                artistId,
                roleName,
                contractTitle,
                parseDecimal(compensationAmount, new BigDecimal("50000")),
                paymentTerms,
                contractStatus,
                parseDate(startDate, LocalDate.now()),
                parseDate(endDate, LocalDate.now().plusMonths(1)),
                notes,
                shootingDates,
                selectedShootingDates,
                workingConditions,
                document,
                session
        );
    }

    private ResponseEntity<?> createContractInternal(Long projectId, Long artistId, String roleName,
                                                   String contractTitle, BigDecimal compensation,
                                                   String paymentTerms, String contractStatus,
                                                   LocalDate startDate, LocalDate endDate,
                                                   String notes, String shootingDates, String selectedShootingDates,
                                                   String workingConditions,
                                                   MultipartFile document, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "MANAGE_CONTRACTS");
        if (projectId == null || artistId == null || contractTitle == null || contractTitle.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Project, Artist, and Contract Title are required."));
        }
        authHelper.requireProjectAccess(session, projectId);
        CastingProject project = projectRepo.findByIdAndCompanyId(projectId, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        String projSt = project.getStatus() == null ? "" : project.getStatus().trim().toUpperCase(Locale.ROOT);
        if ("SENT".equals(projSt) || "REJECTED".equals(projSt) || "CANCELLED".equals(projSt)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Cannot send an audition request for an unaccepted or cancelled project (" + projSt + ")."));
        }
        if (project.getSourceFaceRequestId() != null && faceRequestRepo != null) {
            var frOpt = faceRequestRepo.findById(project.getSourceFaceRequestId());
            if (frOpt.isEmpty() || Set.of("SENT", "REJECTED", "CANCELLED").contains(
                    frOpt.get().getStatus() == null ? "" : frOpt.get().getStatus().trim().toUpperCase(Locale.ROOT))) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", "Face Request must be Accepted before sending Audition Requests."));
            }
        }
        ArtistProfile artist = artistRepo.findById(artistId)
                .orElseThrow(() -> new IllegalArgumentException("Artist not found"));

        ArtistContract c = new ArtistContract();
        c.setCompanyId(company.getId());
        c.setProjectId(project.getId());
        c.setArtistId(artist.getId());
        c.setRoleName(roleName != null && !roleName.isBlank() ? roleName.trim() : project.getTargetCategory());
        c.setContractTitle(contractTitle.trim());
        c.setCompensationAmount(compensation);
        c.setPaymentTerms(paymentTerms != null && !paymentTerms.isBlank() ? paymentTerms.trim() : "50% advance, 50% on wrap");
        c.setContractStatus(contractStatus != null && !contractStatus.isBlank() ? contractStatus.trim().toUpperCase(Locale.ROOT) : "DRAFT");
        c.setStartDate(startDate);
        c.setEndDate(endDate);
        c.setNotes(notes);
        List<LocalDate> parsedSelected = parseIsoDates(selectedShootingDates);
        if (!parsedSelected.isEmpty()) {
            String joinedSelected = parsedSelected.stream().map(LocalDate::toString).collect(java.util.stream.Collectors.joining(","));
            c.setSelectedShootingDates(joinedSelected);
            c.setStartDate(parsedSelected.get(0));
            c.setEndDate(parsedSelected.get(parsedSelected.size() - 1));
            if (shootingDates == null || shootingDates.isBlank()) {
                shootingDates = parsedSelected.size() <= 4
                        ? parsedSelected.stream().map(LocalDate::toString).collect(java.util.stream.Collectors.joining(", "))
                        : parsedSelected.get(0) + " to " + parsedSelected.get(parsedSelected.size() - 1) + " (" + parsedSelected.size() + " dates)";
            }
        }
        if (shootingDates != null && !shootingDates.isBlank()) {
            c.setShootingDates(shootingDates.trim());
        }
        if (workingConditions != null && !workingConditions.isBlank()) {
            c.setWorkingConditions(workingConditions.trim());
        }
        if (document != null && !document.isEmpty()) {
            c.setDocumentPath(fileStorage.store(document, "contracts"));
        }
        ArtistContract saved = contractRepo.save(c);
        if ("SENT".equalsIgnoreCase(saved.getContractStatus())) {
            notificationService.notifyActor(artist,
                    "Contract Available: " + project.getProjectTitle(),
                    company.getCompanyName() + " shared contract '" + saved.getContractTitle() + "' for your signature.",
                    "CONTRACT_SENT",
                    saved.getId());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(toContractMap(saved, project, artist));
    }

    // ==================== 6B. ACTOR ROLE OFFERS ====================

    @GetMapping("/cast-actors-hub")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getCastActorsHub(
            @RequestParam(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "stage", required = false, defaultValue = "ALL") String stage,
            @RequestParam(value = "professionalType", required = false, defaultValue = "ALL") String professionalType,
            @RequestParam(value = "q", required = false, defaultValue = "") String q,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        authHelper.requireTeamPermission(session, "MANAGE_CONTRACTS", "SHORTLIST_ARTISTS", "VIEW_APPLICATIONS");
        if (projectId != null) {
            authHelper.requireProjectAccess(session, projectId);
        }
        List<CastingProject> projects = authHelper.filterProjectsForSession(
                projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId()), session);
        Map<Long, CastingProject> projMap = projects.stream().collect(Collectors.toMap(CastingProject::getId, p -> p));
        List<Long> companyProjIds = projects.stream().map(CastingProject::getId).toList();
        List<Long> targetProjIds = projectId != null
                ? (projMap.containsKey(projectId) ? List.of(projectId) : List.of())
                : companyProjIds;

        Map<Long, ArtistProfile> artistMap = artistRepo.findAll().stream()
                .collect(Collectors.toMap(ArtistProfile::getId, a -> a));
        Map<String, UserRole> roleByEmail = profTypeHelper.loadRoleByEmail();
        List<ProjectApplication> apps = targetProjIds.isEmpty() ? List.of() : appRepo.findByProjectIdInOrderByAppliedAtDesc(targetProjIds);
        List<AuditionSchedule> auditions = auditionRepo.findByCompanyIdOrderByAuditionDateAscIdDesc(company.getId()).stream()
                .filter(au -> projMap.containsKey(au.getProjectId())).toList();
        List<ActorOffer> offers = offerRepo.findByCompanyIdOrderByIdDesc(company.getId()).stream()
                .filter(o -> projMap.containsKey(o.getProjectId())).toList();
        List<ArtistContract> contracts = contractRepo.findByCompanyIdOrderByIdDesc(company.getId()).stream()
                .filter(c -> projMap.containsKey(c.getProjectId())).toList();
        List<ProductionExpense> expenses = authHelper.isTeamMemberSession(session)
                ? List.of()
                : expenseRepo.findByCompanyIdOrderByExpenseDateDescIdDesc(company.getId());
        List<ProductionScheduleItem> schedules = scheduleRepo.findByCompanyIdOrderByScheduleDateAscIdDesc(company.getId());
        List<CommunicationMessage> messages = messageRepo.findByCompanyIdOrderBySentAtDesc(company.getId());

        Set<Long> actorIds = new LinkedHashSet<>();
        apps.forEach(a -> actorIds.add(a.getArtistId()));
        auditions.stream().filter(au -> projectId == null || projectId.equals(au.getProjectId())).forEach(au -> actorIds.add(au.getArtistId()));
        offers.stream().filter(o -> projectId == null || projectId.equals(o.getProjectId())).forEach(o -> actorIds.add(o.getArtistId()));
        contracts.stream().filter(c -> projectId == null || projectId.equals(c.getProjectId())).forEach(c -> actorIds.add(c.getArtistId()));
        expenses.stream().filter(e -> e.getArtistId() != null && (projectId == null || projectId.equals(e.getProjectId()))).forEach(e -> actorIds.add(e.getArtistId()));

        String query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<Map<String, Object>> dossiers = new ArrayList<>();
        BigDecimal totalContracted = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal totalPending = BigDecimal.ZERO;
        int confirmedCount = 0;
        int selectedCount = 0;

        for (Long artistId : actorIds) {
            ArtistProfile a = artistMap.get(artistId);
            if (a == null || !profTypeHelper.matchesFilter(a, roleByEmail, professionalType)) continue;

            List<ProjectApplication> actorApps = apps.stream().filter(pa -> artistId.equals(pa.getArtistId())).toList();
            List<AuditionSchedule> actorAuds = auditions.stream().filter(au -> artistId.equals(au.getArtistId()) && (projectId == null || projectId.equals(au.getProjectId()))).toList();
            List<ActorOffer> actorOffers = offers.stream().filter(o -> artistId.equals(o.getArtistId()) && (projectId == null || projectId.equals(o.getProjectId()))).toList();
            List<ArtistContract> actorContracts = contracts.stream().filter(c -> artistId.equals(c.getArtistId()) && (projectId == null || projectId.equals(c.getProjectId()))).toList();
            List<ProductionExpense> actorExpenses = expenses.stream().filter(e -> artistId.equals(e.getArtistId()) && (projectId == null || projectId.equals(e.getProjectId()))).toList();
            List<ProductionScheduleItem> actorSchedules = schedules.stream()
                    .filter(s -> (projectId == null || (s.getProject() != null && projectId.equals(s.getProject().getId())))
                            && s.getAssignedArtists().stream().anyMatch(sa -> artistId.equals(sa.getId())))
                    .toList();
            List<CommunicationMessage> actorMsgs = messages.stream().filter(m -> artistId.equals(m.getArtistId())).toList();

            ProjectApplication latestApp = actorApps.isEmpty() ? null : actorApps.get(0);
            AuditionSchedule latestAud = actorAuds.isEmpty() ? null : actorAuds.get(0);
            ActorOffer latestOffer = actorOffers.isEmpty() ? null : actorOffers.get(0);
            ArtistContract latestContract = actorContracts.isEmpty() ? null : actorContracts.get(0);

            String pipelineStage = latestOffer != null && "CONFIRMED".equalsIgnoreCase(latestOffer.getStatus()) ? "CONFIRMED"
                    : (latestApp != null ? latestApp.getStatus()
                    : (latestContract != null ? latestContract.getContractStatus()
                    : (latestAud != null ? "AUDITION_" + latestAud.getStatus() : "ACTIVE")));

            if (!"ALL".equalsIgnoreCase(stage)) {
                String stUpper = stage.trim().toUpperCase(Locale.ROOT);
                boolean matchedStage = pipelineStage != null && pipelineStage.toUpperCase(Locale.ROOT).contains(stUpper);
                if ("BACKUP".equals(stUpper) && latestApp != null && latestApp.isBackupCandidate()) matchedStage = true;
                if (!matchedStage) continue;
            }

            if (!query.isEmpty()) {
                String hay = String.join(" ",
                        String.valueOf(a.getFullName()),
                        String.valueOf(a.getCity()),
                        String.valueOf(a.getCategory()),
                        String.valueOf(a.getLanguages()),
                        String.valueOf(a.getSkills()),
                        latestApp != null ? String.valueOf(latestApp.getRoleName()) : "",
                        latestApp != null && projMap.get(latestApp.getProjectId()) != null ? projMap.get(latestApp.getProjectId()).getProjectTitle() : ""
                ).toLowerCase(Locale.ROOT);
                if (!hay.contains(query)) continue;
            }

            BigDecimal contracted = BigDecimal.ZERO;
            if (!actorContracts.isEmpty()) {
                for (ArtistContract c : actorContracts) {
                    if (c.getCompensationAmount() != null) contracted = contracted.add(c.getCompensationAmount());
                }
            } else if (latestOffer != null && latestOffer.getRemuneration() != null) {
                contracted = latestOffer.getRemuneration();
            }

            BigDecimal paid = BigDecimal.ZERO;
            BigDecimal loggedPending = BigDecimal.ZERO;
            for (ProductionExpense e : actorExpenses) {
                BigDecimal amt = e.getAmountInr() != null ? e.getAmountInr() : BigDecimal.ZERO;
                if ("PAID".equalsIgnoreCase(e.getPaymentStatus()) || "REIMBURSED".equalsIgnoreCase(e.getPaymentStatus())) {
                    paid = paid.add(amt);
                } else {
                    loggedPending = loggedPending.add(amt);
                }
            }
            BigDecimal pending = contracted.compareTo(BigDecimal.ZERO) > 0
                    ? contracted.subtract(paid).max(BigDecimal.ZERO)
                    : loggedPending;

            totalContracted = totalContracted.add(contracted);
            totalPaid = totalPaid.add(paid);
            totalPending = totalPending.add(pending);
            if ("CONFIRMED".equalsIgnoreCase(pipelineStage)) confirmedCount++;
            if (Set.of("SELECTED", "OFFER_SENT", "OFFER_ACCEPTED", "CONTRACT_SIGNED", "CONFIRMED").contains(String.valueOf(pipelineStage).toUpperCase(Locale.ROOT))) {
                selectedCount++;
            }

            Long refProjectId = latestApp != null ? latestApp.getProjectId()
                    : (latestOffer != null ? latestOffer.getProjectId()
                    : (latestContract != null ? latestContract.getProjectId()
                    : (latestAud != null ? latestAud.getProjectId() : (projects.isEmpty() ? null : projects.get(0).getId()))));
            CastingProject refProj = refProjectId != null ? projMap.get(refProjectId) : null;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("artistId", a.getId());
            row.put("fullName", a.getFullName());
            row.put("avatarUrl", a.getAvatarUrl());
            row.put("category", a.getCategory());
            row.put("professionalType", profTypeHelper.resolveType(a, roleByEmail));
            row.put("secondaryRoles", a.getSecondaryRoles());
            row.put("city", a.getCity());
            row.put("age", a.getAge());
            row.put("gender", a.getGender());
            row.put("languages", a.getLanguages());
            row.put("expertise", a.getExpertise());
            row.put("skills", a.getSkills());
            row.put("bio", a.getBio());
            row.put("email", a.getEmail());
            row.put("phone", a.getPhone());
            row.put("agencyName", a.getAgencyName());
            row.put("portfolioUrl", a.getPortfolioUrl());
            row.put("videoUrl", a.getVideoUrl());
            row.put("hasVideo", a.isHasVideo());
            row.put("profileVerified", a.isProfileVerified());

            row.put("projectId", refProjectId);
            row.put("projectTitle", refProj != null ? refProj.getProjectTitle() : "Studio Engagement");
            row.put("applicationId", latestApp != null ? latestApp.getId() : null);
            row.put("roleName", latestApp != null && latestApp.getAssignedRole() != null ? latestApp.getAssignedRole()
                    : (latestApp != null ? latestApp.getRoleName()
                    : (latestOffer != null ? latestOffer.getRoleName()
                    : (latestContract != null ? latestContract.getRoleName()
                    : (latestAud != null ? latestAud.getRoleName() : a.getCategory())))));
            row.put("pipelineStage", pipelineStage);
            row.put("backupCandidate", latestApp != null && latestApp.isBackupCandidate());

            row.put("auditionId", latestAud != null ? latestAud.getId() : null);
            row.put("auditionStatus", latestAud != null ? latestAud.getStatus() : null);
            row.put("auditionDate", latestAud != null ? latestAud.getAuditionDate() : null);
            row.put("auditionTime", latestAud != null ? latestAud.getAuditionTime() : null);
            row.put("auditionMode", latestAud != null ? latestAud.getAuditionMode() : null);
            row.put("auditionRating", latestAud != null ? latestAud.getRating() : (latestApp != null ? latestApp.getRating() : null));
            row.put("auditionFeedback", latestAud != null ? latestAud.getFeedback() : (latestApp != null ? latestApp.getInternalComment() : null));
            row.put("auditionVideoUrl", latestAud != null && latestAud.getAuditionVideoUrl() != null ? latestAud.getAuditionVideoUrl()
                    : (latestApp != null ? latestApp.getAuditionVideoUrl() : null));

            row.put("offerId", latestOffer != null ? latestOffer.getId() : null);
            row.put("offerStatus", latestOffer != null ? latestOffer.getStatus() : null);
            row.put("remuneration", latestOffer != null ? latestOffer.getRemuneration() : (latestContract != null ? latestContract.getCompensationAmount() : null));
            row.put("remunerationBasis", latestOffer != null ? latestOffer.getRemunerationBasis() : null);
            row.put("shootingDates", latestOffer != null && latestOffer.getShootingDates() != null ? latestOffer.getShootingDates()
                    : (latestContract != null ? latestContract.getShootingDates() : null));
            row.put("workingConditions", latestOffer != null && latestOffer.getWorkingConditions() != null ? latestOffer.getWorkingConditions()
                    : (latestContract != null ? latestContract.getWorkingConditions() : null));

            row.put("contractId", latestContract != null ? latestContract.getId() : null);
            row.put("contractTitle", latestContract != null ? latestContract.getContractTitle() : null);
            row.put("contractStatus", latestContract != null ? latestContract.getContractStatus() : null);
            row.put("paymentTerms", latestContract != null ? latestContract.getPaymentTerms() : null);
            row.put("contractDocumentPath", latestContract != null ? latestContract.getDocumentPath() : null);
            row.put("actorSignatureName", latestContract != null ? latestContract.getActorSignatureName() : null);
            row.put("actorSignedAt", latestContract != null ? latestContract.getActorSignedAt() : null);

            row.put("contractedInr", contracted);
            row.put("paidInr", paid);
            row.put("pendingInr", pending);
            row.put("payments", actorExpenses.stream()
                    .map(e -> toExpenseMap(e, projMap.get(e.getProjectId()), a))
                    .toList());
            row.put("shootSchedules", actorSchedules.stream().map(s -> Map.<String, Object>of(
                    "id", s.getId(),
                    "sceneTitle", s.getSceneTitle() != null ? s.getSceneTitle() : "Shoot Day",
                    "scheduleDate", s.getScheduleDate() != null ? s.getScheduleDate().toString() : "",
                    "callTime", s.getCallTime() != null ? s.getCallTime() : "",
                    "locationName", s.getLocationName() != null ? s.getLocationName() : "",
                    "status", s.getStatus() != null ? s.getStatus() : "SCHEDULED"
            )).toList());
            row.put("messagesCount", actorMsgs.size());
            dossiers.add(row);
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalActors", dossiers.size());
        summary.put("confirmedCount", confirmedCount);
        summary.put("selectedCount", selectedCount);
        summary.put("totalContractedInr", totalContracted);
        summary.put("totalPaidInr", totalPaid);
        summary.put("totalPendingInr", totalPending);

        if (!activePass) {
            dossiers.forEach(authHelper::redactLockedTalentMap);
        }
        return ResponseEntity.ok(Map.of(
                "hasActivePass", activePass,
                "summary", summary,
                "actors", dossiers,
                "projects", projects.stream().map(this::toCompactProject).toList()
        ));
    }

    @GetMapping("/offers/context/{applicationId}")
    public ResponseEntity<?> getOfferContext(@PathVariable("applicationId") Long applicationId, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "MANAGE_CONTRACTS", "SHORTLIST_ARTISTS");
        ProjectApplication app = appRepo.findById(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Application not found"));
        CastingProject project = projectRepo.findByIdAndCompanyId(app.getProjectId(), company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Unauthorized project access"));
        authHelper.requireProjectAccess(session, project.getId());
        ArtistProfile artist = artistRepo.findById(app.getArtistId())
                .orElseThrow(() -> new IllegalArgumentException("Artist not found"));

        List<Map<String, Object>> availability = loadArtistCalendarEntries(artist);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("applicationId", app.getId());
        out.put("artistId", artist.getId());
        out.put("artistName", artist.getFullName());
        out.put("projectId", project.getId());
        out.put("projectTitle", project.getProjectTitle());
        out.put("projectShootingStartDate", project.getShootingStartDate() != null ? project.getShootingStartDate().toString() : "");
        out.put("projectShootingEndDate", project.getShootingEndDate() != null ? project.getShootingEndDate().toString() : "");
        out.put("availability", availability);
        return ResponseEntity.ok(out);
    }

    private List<Map<String, Object>> loadArtistCalendarEntries(ArtistProfile artist) {
        if (userAccountRepo == null || availabilityRepo == null || artist == null || artist.getEmail() == null) {
            return List.of();
        }
        return userAccountRepo.findFirstByEmailIgnoreCase(artist.getEmail())
                .map(u -> availabilityRepo.findByUserOrderByAvailableDateAsc(u).stream()
                        .map(a -> Map.<String, Object>of(
                                "date", a.getAvailableDate().toString(),
                                "status", a.getStatus() == null ? "AVAILABLE" : a.getStatus(),
                                "note", a.getNote() == null ? "" : a.getNote()
                        )).toList())
                .orElse(List.of());
    }

    private List<LocalDate> parseIsoDates(String rawSelected) {
        if (rawSelected == null || rawSelected.isBlank()) return List.of();
        List<LocalDate> dates = new ArrayList<>();
        for (String token : rawSelected.split(",")) {
            String t = token.trim();
            if (!t.isBlank()) {
                try { dates.add(LocalDate.parse(t)); } catch (Exception ignored) {}
            }
        }
        return dates.stream().distinct().sorted().toList();
    }

    @GetMapping("/offers")
    public ResponseEntity<?> listActorOffers(HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        authHelper.requireTeamPermission(session, "MANAGE_CONTRACTS", "SHORTLIST_ARTISTS");
        Map<Long, CastingProject> projMap = authHelper.filterProjectsForSession(
                        projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId()), session)
                .stream().collect(Collectors.toMap(CastingProject::getId, p -> p));
        Map<Long, ArtistProfile> artistMap = artistRepo.findAll().stream()
                .collect(Collectors.toMap(ArtistProfile::getId, a -> a));
        Map<Long, ArtistContract> contractByOfferId = contractRepo.findByCompanyIdOrderByIdDesc(company.getId()).stream()
                .filter(c -> c.getOfferId() != null)
                .collect(Collectors.toMap(ArtistContract::getOfferId, c -> c, (a, b) -> a));

        List<Map<String, Object>> list = offerRepo.findByCompanyIdOrderByIdDesc(company.getId()).stream()
                .filter(o -> projMap.containsKey(o.getProjectId()))
                .map(o -> toOfferMap(o, projMap.get(o.getProjectId()), artistMap.get(o.getArtistId()), contractByOfferId.get(o.getId())))
                .toList();
        if (!activePass) {
            list = list.stream().map(authHelper::redactLockedTalentMap).toList();
        }
        return ResponseEntity.ok(Map.of("hasActivePass", activePass, "offers", list));
    }

    @PostMapping("/offers")
    public ResponseEntity<?> sendActorOffer(@RequestBody Map<String, Object> body, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "MANAGE_CONTRACTS", "SHORTLIST_ARTISTS");
        Long appId = parseLong(body.get("applicationId"));
        if (appId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "applicationId is required."));
        }
        ProjectApplication app = appRepo.findById(appId)
                .orElseThrow(() -> new IllegalArgumentException("Application not found"));
        CastingProject project = projectRepo.findByIdAndCompanyId(app.getProjectId(), company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Unauthorized project access"));
        authHelper.requireProjectAccess(session, project.getId());
        ArtistProfile artist = artistRepo.findById(app.getArtistId())
                .orElseThrow(() -> new IllegalArgumentException("Artist not found"));

        ActorOffer offer = offerRepo.findByApplicationId(app.getId()).orElseGet(ActorOffer::new);
        offer.setCompanyId(company.getId());
        offer.setProjectId(project.getId());
        offer.setActingRequirementId(app.getActingRequirementId());
        offer.setApplicationId(app.getId());
        offer.setArtistId(artist.getId());
        offer.setRoleName(str(body.get("roleName"), app.getAssignedRole() != null ? app.getAssignedRole() : app.getRoleName()));
        offer.setRoleDetails(str(body.get("roleDetails"), "Character role offer for " + project.getProjectTitle()));
        offer.setRemuneration(parseDecimal(body.get("remuneration"), new BigDecimal("50000")));
        offer.setRemunerationBasis(str(body.get("remunerationBasis"), "Per Project"));
        String rawSelected = str(body.get("selectedShootingDates"), "");
        List<LocalDate> selectedDatesList = new ArrayList<>();
        if (!rawSelected.isBlank()) {
            for (String token : rawSelected.split(",")) {
                String t = token.trim();
                if (!t.isBlank()) {
                    try { selectedDatesList.add(LocalDate.parse(t)); } catch (Exception ignored) {}
                }
            }
            selectedDatesList = selectedDatesList.stream().distinct().sorted().toList();
        }

        LocalDate shootStart = !selectedDatesList.isEmpty() ? selectedDatesList.get(0)
                : parseDate(body.get("shootingStartDate"), project.getShootingStartDate());
        LocalDate shootEnd = !selectedDatesList.isEmpty() ? selectedDatesList.get(selectedDatesList.size() - 1)
                : parseDate(body.get("shootingEndDate"), project.getShootingEndDate());
        String rawDates = str(body.get("shootingDates"), "");
        if (shootStart == null && !rawDates.isBlank()) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{4}-\\d{2}-\\d{2})").matcher(rawDates);
            if (m.find()) shootStart = LocalDate.parse(m.group(1));
            if (m.find()) shootEnd = LocalDate.parse(m.group(1));
        }
        if (shootStart != null && shootEnd == null) {
            shootEnd = shootStart;
        }
        if (shootStart != null && shootEnd != null && shootEnd.isBefore(shootStart)) {
            shootEnd = shootStart;
        }
        String joinedSelected = selectedDatesList.stream().map(LocalDate::toString).collect(Collectors.joining(","));
        String formattedDates = !rawDates.isBlank() ? rawDates
                : (!selectedDatesList.isEmpty()
                    ? selectedDatesList.stream().map(LocalDate::toString).collect(Collectors.joining(", "))
                    : (shootStart != null
                        ? (shootEnd != null && !shootEnd.equals(shootStart) ? shootStart + " to " + shootEnd : shootStart.toString())
                        : "TBD"));
        offer.setSelectedShootingDates(joinedSelected.isBlank() ? null : joinedSelected);
        offer.setShootingStartDate(shootStart);
        offer.setShootingEndDate(shootEnd);
        offer.setShootingDates(formattedDates);
        offer.setWorkingConditions(str(body.get("workingConditions"), "Standard call sheet & production safety terms."));
        offer.setOfferMessage(str(body.get("offerMessage"), "We are delighted to offer you this role!"));
        offer.setStatus("OFFER_SENT");
        offer.setUpdatedAt(LocalDateTime.now());
        ActorOffer saved = offerRepo.save(offer);

        app.setStatus("OFFER_SENT");
        app.setAssignedRole(saved.getRoleName());
        app.setUpdatedAt(LocalDateTime.now());
        appRepo.save(app);

        ArtistContract linkedContract = contractRepo.findFirstByOfferIdOrderByIdDesc(saved.getId()).orElse(null);
        if (Boolean.parseBoolean(String.valueOf(body.getOrDefault("createContract", "true"))) && linkedContract == null) {
            ArtistContract c = new ArtistContract();
            c.setCompanyId(company.getId());
            c.setProjectId(project.getId());
            c.setArtistId(artist.getId());
            c.setApplicationId(app.getId());
            c.setOfferId(saved.getId());
            c.setRoleName(saved.getRoleName());
            c.setContractTitle(str(body.get("contractTitle"), project.getProjectTitle() + " — " + saved.getRoleName() + " Agreement"));
            c.setCompensationAmount(saved.getRemuneration());
            c.setPaymentTerms(str(body.get("paymentTerms"), "50% advance, 50% on wrap"));
            c.setWorkingConditions(saved.getWorkingConditions());
            c.setShootingDates(saved.getShootingDates());
            c.setContractStatus("SENT");
            c.setStartDate(saved.getShootingStartDate() != null ? saved.getShootingStartDate() : (project.getShootingStartDate() != null ? project.getShootingStartDate() : LocalDate.now()));
            c.setEndDate(saved.getShootingEndDate() != null ? saved.getShootingEndDate() : (project.getShootingEndDate() != null ? project.getShootingEndDate() : LocalDate.now().plusMonths(1)));
            c.setNotes(saved.getWorkingConditions());
            linkedContract = contractRepo.save(c);
        }

        notificationService.notifyActor(artist,
                "Role Offer Received: " + project.getProjectTitle(),
                company.getCompanyName() + " sent a role offer for '" + saved.getRoleName() + "' (₹"
                        + saved.getRemuneration() + "). Review, accept, and sign your contract to confirm.",
                "ROLE_OFFER_SENT",
                saved.getId());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(toOfferMap(saved, project, artist, linkedContract));
    }

    @PutMapping("/contracts/{id}")
    public ResponseEntity<?> updateContract(@PathVariable("id") Long id,
                                            @RequestBody Map<String, Object> body,
                                            HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "MANAGE_CONTRACTS");
        ArtistContract c = contractRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Contract not found"));
        authHelper.requireProjectAccess(session, c.getProjectId());
        String previousStatus = c.getContractStatus();
        if (body.containsKey("contractTitle")) c.setContractTitle(str(body.get("contractTitle"), c.getContractTitle()));
        if (body.containsKey("contractStatus")) c.setContractStatus(str(body.get("contractStatus"), c.getContractStatus()).toUpperCase(Locale.ROOT));
        if (body.containsKey("compensationAmount")) c.setCompensationAmount(parseDecimal(body.get("compensationAmount"), c.getCompensationAmount()));
        if (body.containsKey("paymentTerms")) c.setPaymentTerms(str(body.get("paymentTerms"), c.getPaymentTerms()));
        if (body.containsKey("startDate")) c.setStartDate(parseDate(body.get("startDate"), c.getStartDate()));
        if (body.containsKey("endDate")) c.setEndDate(parseDate(body.get("endDate"), c.getEndDate()));
        if (body.containsKey("notes")) c.setNotes(str(body.get("notes"), c.getNotes()));
        if (body.containsKey("shootingDates")) c.setShootingDates(str(body.get("shootingDates"), c.getShootingDates()));
        if (body.containsKey("selectedShootingDates")) {
            List<LocalDate> parsed = parseIsoDates(str(body.get("selectedShootingDates"), ""));
            c.setSelectedShootingDates(parsed.isEmpty() ? null : parsed.stream().map(LocalDate::toString).collect(java.util.stream.Collectors.joining(",")));
        }
        if (body.containsKey("workingConditions")) c.setWorkingConditions(str(body.get("workingConditions"), c.getWorkingConditions()));
        ArtistContract saved = contractRepo.save(c);

        CastingProject p = projectRepo.findById(saved.getProjectId()).orElse(null);
        ArtistProfile a = artistRepo.findById(saved.getArtistId()).orElse(null);
        if (availabilitySyncService != null && a != null) {
            availabilitySyncService.syncForArtist(a);
        }
        if ("SENT".equalsIgnoreCase(saved.getContractStatus()) && !"SENT".equalsIgnoreCase(previousStatus)) {
            notificationService.notifyActor(a,
                    "Contract Available: " + (p != null ? p.getProjectTitle() : "Movie Project"),
                    company.getCompanyName() + " shared contract '" + saved.getContractTitle() + "' for your signature.",
                    "CONTRACT_SENT",
                    saved.getId());
        }
        return ResponseEntity.ok(toContractMap(saved, p, a));
    }

    @DeleteMapping("/contracts/{id}")
    public ResponseEntity<?> deleteContract(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireTeamPermission(session, "MANAGE_CONTRACTS");
        ArtistContract c = contractRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Contract not found"));
        authHelper.requireProjectAccess(session, c.getProjectId());
        Long artistId = c.getArtistId();
        contractRepo.delete(c);
        if (availabilitySyncService != null && artistId != null) {
            artistRepo.findById(artistId).ifPresent(availabilitySyncService::syncForArtist);
        }
        return ResponseEntity.ok(Map.of("message", "Contract deleted"));
    }

    // ==================== 7. PAYMENT & EXPENSE TRACKING ====================

    @GetMapping("/expenses")
    public ResponseEntity<?> listExpenses(HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        authHelper.requireCompanyOwner(session);
        Map<Long, CastingProject> projectById = projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId())
                .stream().collect(Collectors.toMap(CastingProject::getId, p -> p));
        Map<Long, ArtistProfile> artistById = artistRepo.findAll()
                .stream().collect(Collectors.toMap(ArtistProfile::getId, a -> a));

        List<ProductionExpense> raw = expenseRepo.findByCompanyIdOrderByExpenseDateDescIdDesc(company.getId());
        List<Map<String, Object>> expenses = raw.stream()
                .map(e -> toExpenseMap(e,
                        e.getProjectId() != null ? projectById.get(e.getProjectId()) : null,
                        e.getArtistId() != null ? artistById.get(e.getArtistId()) : null))
                .toList();

        BigDecimal totalPaid = raw.stream()
                .filter(e -> "PAID".equalsIgnoreCase(e.getPaymentStatus()) || "REIMBURSED".equalsIgnoreCase(e.getPaymentStatus()))
                .map(ProductionExpense::getAmountInr).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalPending = raw.stream()
                .filter(e -> "PENDING".equalsIgnoreCase(e.getPaymentStatus()))
                .map(ProductionExpense::getAmountInr).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal subscriptionPaid = paymentRepo.findByCompanyIdOrderByPaidAtDesc(company.getId()).stream()
                .map(SubscriptionPayment::getTotalPaidInr).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Map<String, Object>> expenseArtists = artistById.values().stream().map(this::toCompactArtist).toList();
        if (!activePass) {
            expenses = expenses.stream().map(authHelper::redactLockedTalentMap).toList();
            expenseArtists = expenseArtists.stream().map(authHelper::redactLockedTalentMap).toList();
        }
        return ResponseEntity.ok(Map.of(
                "hasActivePass", activePass,
                "expenses", expenses,
                "summary", Map.of(
                        "totalEntries", raw.size(),
                        "paidInr", totalPaid,
                        "pendingInr", totalPending,
                        "totalExpensesInr", totalPaid.add(totalPending),
                        "subscriptionPaidInr", subscriptionPaid
                ),
                "projects", projectById.values().stream().map(this::toCompactProject).toList(),
                "artists", expenseArtists
        ));
    }

    @PostMapping("/expenses")
    public ResponseEntity<?> addExpense(@RequestBody Map<String, Object> body, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        String title = str(body.get("title"), "");
        BigDecimal amount = parseDecimal(body.get("amountInr"), null);
        if (title.isBlank() || amount == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Expense title and amount are required."));
        }
        Long projectId = parseLong(body.get("projectId"));
        if (projectId != null) {
            projectRepo.findByIdAndCompanyId(projectId, company.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        }
        Long artistId = parseLong(body.get("artistId"));
        if (artistId != null) {
            artistRepo.findById(artistId).orElseThrow(() -> new IllegalArgumentException("Artist not found"));
            BigDecimal contractCap = contractRepo.findByCompanyIdOrderByIdDesc(company.getId()).stream()
                    .filter(c -> Objects.equals(c.getArtistId(), artistId))
                    .filter(c -> projectId == null || c.getProjectId() == null || Objects.equals(c.getProjectId(), projectId))
                    .filter(c -> Set.of("SIGNED", "ACCEPTED", "ACTIVE", "COMPLETED").contains(
                            c.getContractStatus() == null ? "" : c.getContractStatus().trim().toUpperCase(Locale.ROOT)))
                    .map(ArtistContract::getCompensationAmount)
                    .filter(a -> a != null && a.compareTo(BigDecimal.ZERO) > 0)
                    .findFirst()
                    .orElse(BigDecimal.ZERO);
            if (contractCap.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal alreadyPaid = expenseRepo.findByCompanyIdOrderByExpenseDateDescIdDesc(company.getId()).stream()
                        .filter(e -> Objects.equals(e.getArtistId(), artistId))
                        .filter(e -> projectId == null || e.getProjectId() == null || Objects.equals(e.getProjectId(), projectId))
                        .filter(e -> Set.of("PAID", "REIMBURSED", "ADVANCE_PAID", "PARTIALLY_PAID").contains(
                                e.getPaymentStatus() == null ? "" : e.getPaymentStatus().trim().toUpperCase(Locale.ROOT)))
                        .map(e -> e.getAmountInr() != null ? e.getAmountInr() : BigDecimal.ZERO)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal gstAllowance = alreadyPaid.compareTo(BigDecimal.ZERO) == 0
                        ? contractCap.multiply(new BigDecimal("0.18")).setScale(2, java.math.RoundingMode.HALF_UP)
                        : BigDecimal.ZERO;
                BigDecimal remAllowed = contractCap.add(gstAllowance).subtract(alreadyPaid).max(BigDecimal.ZERO);
                if (remAllowed.compareTo(BigDecimal.ZERO) == 0) {
                    return ResponseEntity.status(HttpStatus.CONFLICT)
                            .body(Map.of("error", "Payment is already completed for the full contracted amount (₹" + contractCap + ")."));
                }
                if (amount.compareTo(remAllowed) > 0) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("error", "Payment amount (₹" + amount + ") exceeds the remaining contract balance"
                                    + (gstAllowance.compareTo(BigDecimal.ZERO) > 0 ? " with 18% GST" : "")
                                    + " (₹" + remAllowed + ")."));
                }
            }
        }

        ProductionExpense ex = new ProductionExpense();
        ex.setCompanyId(company.getId());
        ex.setProjectId(projectId);
        ex.setArtistId(artistId);
        ex.setCategory(str(body.get("category"), "ARTIST_FEE").toUpperCase(Locale.ROOT));
        ex.setTitle(title);
        ex.setAmountInr(amount);
        ex.setPaymentStatus(str(body.get("paymentStatus"), "PENDING").toUpperCase(Locale.ROOT));
        ex.setPaymentMethod(str(body.get("paymentMethod"), "UPI"));
        ex.setExpenseDate(parseDate(body.get("expenseDate"), LocalDate.now()));
        ex.setNotes(str(body.get("notes"), null));
        ProductionExpense saved = expenseRepo.save(ex);
        String savedSt = saved.getPaymentStatus() == null ? "" : saved.getPaymentStatus().trim().toUpperCase(Locale.ROOT);
        Long savedArtistId = saved.getArtistId();
        Long savedProjectId = saved.getProjectId();
        BigDecimal savedAmt = saved.getAmountInr() != null ? saved.getAmountInr() : BigDecimal.ZERO;
        if (savedArtistId != null && savedAmt.compareTo(BigDecimal.ZERO) > 0
                && Set.of("PAID", "REIMBURSED", "ADVANCE_PAID", "PARTIALLY_PAID").contains(savedSt)) {
            BigDecimal toDeduct = savedAmt;
            List<ProductionExpense> pendingSame = expenseRepo.findByCompanyIdOrderByExpenseDateDescIdDesc(company.getId()).stream()
                    .filter(e -> !Objects.equals(e.getId(), saved.getId()))
                    .filter(e -> Objects.equals(e.getArtistId(), savedArtistId))
                    .filter(e -> savedProjectId == null || e.getProjectId() == null || Objects.equals(e.getProjectId(), savedProjectId))
                    .filter(e -> "PENDING".equalsIgnoreCase(e.getPaymentStatus()))
                    .toList();
            for (ProductionExpense pend : pendingSame) {
                if (toDeduct.compareTo(BigDecimal.ZERO) <= 0) break;
                BigDecimal pendAmt = pend.getAmountInr() != null ? pend.getAmountInr() : BigDecimal.ZERO;
                if (pendAmt.compareTo(toDeduct) <= 0) {
                    toDeduct = toDeduct.subtract(pendAmt);
                    expenseRepo.delete(pend);
                } else {
                    pend.setAmountInr(pendAmt.subtract(toDeduct));
                    expenseRepo.save(pend);
                    toDeduct = BigDecimal.ZERO;
                }
            }
        }

        CastingProject p = projectId != null ? projectRepo.findById(projectId).orElse(null) : null;
        ArtistProfile a = artistId != null ? artistRepo.findById(artistId).orElse(null) : null;
        if (a != null) {
            boolean isPaid = "PAID".equalsIgnoreCase(saved.getPaymentStatus()) || "REIMBURSED".equalsIgnoreCase(saved.getPaymentStatus());
            notificationService.notifyActor(a,
                    (isPaid ? "Actor Fee Paid: " : "Actor Fee Logged: ") + saved.getTitle(),
                    company.getCompanyName() + (isPaid ? " paid INR " : " logged a pending fee of INR ")
                            + saved.getAmountInr() + " via " + saved.getPaymentMethod() + ".",
                    isPaid ? "ACTOR_PAYMENT_PAID" : "ACTOR_PAYMENT_PENDING",
                    saved.getId());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(toExpenseMap(saved, p, a));
    }

    @PutMapping("/expenses/{id}")
    public ResponseEntity<?> updateExpense(@PathVariable("id") Long id,
                                           @RequestBody Map<String, Object> body,
                                           HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        ProductionExpense ex = expenseRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Expense not found"));
        if (body.containsKey("title")) ex.setTitle(str(body.get("title"), ex.getTitle()));
        if (body.containsKey("category")) ex.setCategory(str(body.get("category"), ex.getCategory()).toUpperCase(Locale.ROOT));
        if (body.containsKey("amountInr")) ex.setAmountInr(parseDecimal(body.get("amountInr"), ex.getAmountInr()));
        String prevStatus = ex.getPaymentStatus();
        if (body.containsKey("paymentStatus")) ex.setPaymentStatus(str(body.get("paymentStatus"), ex.getPaymentStatus()).toUpperCase(Locale.ROOT));
        if (body.containsKey("paymentMethod")) ex.setPaymentMethod(str(body.get("paymentMethod"), ex.getPaymentMethod()));
        if (body.containsKey("expenseDate")) ex.setExpenseDate(parseDate(body.get("expenseDate"), ex.getExpenseDate()));
        if (body.containsKey("notes")) ex.setNotes(str(body.get("notes"), ex.getNotes()));
        ProductionExpense saved = expenseRepo.save(ex);
        String savedSt = saved.getPaymentStatus() == null ? "" : saved.getPaymentStatus().trim().toUpperCase(Locale.ROOT);
        Long savedArtistId = saved.getArtistId();
        Long savedProjectId = saved.getProjectId();
        BigDecimal savedAmt = saved.getAmountInr() != null ? saved.getAmountInr() : BigDecimal.ZERO;
        if (savedArtistId != null && savedAmt.compareTo(BigDecimal.ZERO) > 0
                && !"PAID".equalsIgnoreCase(prevStatus) && !"REIMBURSED".equalsIgnoreCase(prevStatus)
                && Set.of("PAID", "REIMBURSED", "ADVANCE_PAID", "PARTIALLY_PAID").contains(savedSt)) {
            BigDecimal toDeduct = savedAmt;
            List<ProductionExpense> pendingSame = expenseRepo.findByCompanyIdOrderByExpenseDateDescIdDesc(company.getId()).stream()
                    .filter(e -> !Objects.equals(e.getId(), saved.getId()))
                    .filter(e -> Objects.equals(e.getArtistId(), savedArtistId))
                    .filter(e -> savedProjectId == null || e.getProjectId() == null || Objects.equals(e.getProjectId(), savedProjectId))
                    .filter(e -> "PENDING".equalsIgnoreCase(e.getPaymentStatus()))
                    .toList();
            for (ProductionExpense pend : pendingSame) {
                if (toDeduct.compareTo(BigDecimal.ZERO) <= 0) break;
                BigDecimal pendAmt = pend.getAmountInr() != null ? pend.getAmountInr() : BigDecimal.ZERO;
                if (pendAmt.compareTo(toDeduct) <= 0) {
                    toDeduct = toDeduct.subtract(pendAmt);
                    expenseRepo.delete(pend);
                } else {
                    pend.setAmountInr(pendAmt.subtract(toDeduct));
                    expenseRepo.save(pend);
                    toDeduct = BigDecimal.ZERO;
                }
            }
        }

        CastingProject p = saved.getProjectId() != null ? projectRepo.findById(saved.getProjectId()).orElse(null) : null;
        ArtistProfile a = saved.getArtistId() != null ? artistRepo.findById(saved.getArtistId()).orElse(null) : null;
        boolean nowPaid = "PAID".equalsIgnoreCase(saved.getPaymentStatus()) || "REIMBURSED".equalsIgnoreCase(saved.getPaymentStatus());
        boolean wasPaid = "PAID".equalsIgnoreCase(prevStatus) || "REIMBURSED".equalsIgnoreCase(prevStatus);
        if (a != null && nowPaid && !wasPaid) {
            notificationService.notifyActor(a,
                    "Actor Fee Paid: " + saved.getTitle(),
                    company.getCompanyName() + " marked INR " + saved.getAmountInr() + " as " + saved.getPaymentStatus() + ".",
                    "ACTOR_PAYMENT_PAID",
                    saved.getId());
        }
        return ResponseEntity.ok(toExpenseMap(saved, p, a));
    }

    @DeleteMapping("/expenses/{id}")
    public ResponseEntity<?> deleteExpense(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        ProductionExpense ex = expenseRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Expense not found"));
        expenseRepo.delete(ex);
        return ResponseEntity.ok(Map.of("message", "Expense deleted"));
    }

    // ==================== ANALYTICS & MAPPERS ====================

    private Map<String, Object> buildAnalyticsPayload(CastingCompany company) {
        List<ArtistProfile> allArtists = artistRepo.findAll();
        Map<Long, ArtistProfile> artistById = allArtists.stream()
                .collect(Collectors.toMap(ArtistProfile::getId, a -> a));
        List<CastingProject> projects = projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId());
        Map<Long, CastingProject> projectById = projects.stream()
                .collect(Collectors.toMap(CastingProject::getId, p -> p));
        List<Long> projectIds = projects.stream().map(CastingProject::getId).toList();
        List<ProjectApplication> allApps = projectIds.isEmpty() ? List.of() : appRepo.findByProjectIdInOrderByAppliedAtDesc(projectIds);
        List<AuditionSchedule> allAuds = auditionRepo.findByCompanyIdOrderByAuditionDateAscIdDesc(company.getId());
        List<ArtistContract> contracts = contractRepo.findByCompanyIdOrderByIdDesc(company.getId());
        List<ProductionExpense> expenses = expenseRepo.findByCompanyIdOrderByExpenseDateDescIdDesc(company.getId());
        List<SubscriptionPayment> payments = paymentRepo.findByCompanyIdOrderByPaidAtDesc(company.getId());

        long verifiedCount = allArtists.stream().filter(ArtistProfile::isProfileVerified).count();
        long withVideo = allArtists.stream().filter(ArtistProfile::isHasVideo).count();
        Map<String, Long> byCategory = allArtists.stream()
                .collect(Collectors.groupingBy(a -> a.getCategory() != null ? a.getCategory() : "Other", LinkedHashMap::new, Collectors.counting()));
        Map<String, Long> byCity = allArtists.stream()
                .collect(Collectors.groupingBy(a -> a.getCity() != null ? a.getCity() : "Unknown", LinkedHashMap::new, Collectors.counting()));

        Map<String, Object> actorReport = new LinkedHashMap<>();
        actorReport.put("totalActors", allArtists.size());
        actorReport.put("verifiedActors", verifiedCount);
        actorReport.put("pendingVerification", allArtists.size() - verifiedCount);
        actorReport.put("withVideo", withVideo);
        actorReport.put("byCategory", byCategory);
        actorReport.put("byCity", byCity);

        List<Map<String, Object>> projectReport = new ArrayList<>();
        for (CastingProject p : projects) {
            List<ProjectApplication> pApps = allApps.stream().filter(pa -> p.getId().equals(pa.getProjectId())).toList();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("projectId", p.getId());
            row.put("projectTitle", p.getProjectTitle());
            row.put("status", p.getStatus());
            row.put("targetCategory", p.getTargetCategory());
            row.put("totalApplications", pApps.size());
            row.put("applied", pApps.stream().filter(a -> "APPLIED".equalsIgnoreCase(a.getStatus())).count());
            row.put("shortlisted", pApps.stream().filter(a -> "SHORTLISTED".equalsIgnoreCase(a.getStatus())).count());
            row.put("invited", pApps.stream().filter(a -> "INVITED".equalsIgnoreCase(a.getStatus())).count());
            row.put("selected", pApps.stream().filter(a -> "SELECTED".equalsIgnoreCase(a.getStatus()) && !a.isBackupCandidate()).count());
            row.put("backups", pApps.stream().filter(ProjectApplication::isBackupCandidate).count());
            row.put("rejected", pApps.stream().filter(a -> "REJECTED".equalsIgnoreCase(a.getStatus())).count());
            projectReport.add(row);
        }

        long audScheduled = allAuds.stream().filter(a -> "SCHEDULED".equalsIgnoreCase(a.getStatus()) || "RESCHEDULED".equalsIgnoreCase(a.getStatus())).count();
        long audCompleted = allAuds.stream().filter(a -> "COMPLETED".equalsIgnoreCase(a.getStatus())).count();
        long audCancelled = allAuds.stream().filter(a -> "CANCELLED".equalsIgnoreCase(a.getStatus())).count();
        long audOnline = allAuds.stream().filter(a -> "Online".equalsIgnoreCase(a.getAuditionMode())).count();
        double avgRating = allAuds.stream().map(AuditionSchedule::getRating).filter(Objects::nonNull)
                .mapToInt(Integer::intValue).average().orElse(0.0);

        Map<String, Object> auditionReport = new LinkedHashMap<>();
        auditionReport.put("total", allAuds.size());
        auditionReport.put("scheduled", audScheduled);
        auditionReport.put("completed", audCompleted);
        auditionReport.put("cancelled", audCancelled);
        auditionReport.put("online", audOnline);
        auditionReport.put("offline", allAuds.size() - audOnline);
        auditionReport.put("averageRating", Math.round(avgRating * 10.0) / 10.0);

        List<Map<String, Object>> selectionReport = allApps.stream()
                .filter(pa -> "SELECTED".equalsIgnoreCase(pa.getStatus())
                        || "SHORTLISTED".equalsIgnoreCase(pa.getStatus())
                        || pa.isBackupCandidate())
                .map(pa -> {
                    ArtistProfile a = artistById.get(pa.getArtistId());
                    CastingProject p = projectById.get(pa.getProjectId());
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("applicationId", pa.getId());
                    row.put("artistId", pa.getArtistId());
                    row.put("artistName", a != null ? a.getFullName() : "Artist #" + pa.getArtistId());
                    row.put("projectTitle", p != null ? p.getProjectTitle() : "Project #" + pa.getProjectId());
                    row.put("assignedRole", pa.getAssignedRole() != null ? pa.getAssignedRole() : pa.getRoleName());
                    row.put("status", pa.getStatus());
                    row.put("backupCandidate", pa.isBackupCandidate());
                    row.put("rating", pa.getRating());
                    return row;
                }).toList();

        List<Map<String, Object>> monthlyActivity = new ArrayList<>();
        DateTimeFormatter monthFmt = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);
        YearMonth nowYm = YearMonth.now();
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = nowYm.minusMonths(i);
            long mApps = allApps.stream().filter(a -> a.getAppliedAt() != null && YearMonth.from(a.getAppliedAt()).equals(ym)).count();
            long mAuds = allAuds.stream().filter(a -> a.getAuditionDate() != null && YearMonth.from(a.getAuditionDate()).equals(ym)).count();
            long mSel = allApps.stream().filter(a -> "SELECTED".equalsIgnoreCase(a.getStatus()) && a.getAppliedAt() != null && YearMonth.from(a.getAppliedAt()).equals(ym)).count();
            BigDecimal mExp = expenses.stream()
                    .filter(e -> e.getExpenseDate() != null && YearMonth.from(e.getExpenseDate()).equals(ym))
                    .map(ProductionExpense::getAmountInr).reduce(BigDecimal.ZERO, BigDecimal::add);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("month", ym.format(monthFmt));
            row.put("applications", mApps);
            row.put("auditions", mAuds);
            row.put("selections", mSel);
            row.put("expensesInr", mExp);
            monthlyActivity.add(row);
        }

        BigDecimal subscriptionPaid = payments.stream()
                .map(SubscriptionPayment::getTotalPaidInr).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal expensesPaid = expenses.stream()
                .filter(e -> "PAID".equalsIgnoreCase(e.getPaymentStatus()) || "REIMBURSED".equalsIgnoreCase(e.getPaymentStatus()))
                .map(ProductionExpense::getAmountInr).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal expensesPending = expenses.stream()
                .filter(e -> "PENDING".equalsIgnoreCase(e.getPaymentStatus()))
                .map(ProductionExpense::getAmountInr).reduce(BigDecimal.ZERO, BigDecimal::add);
        long activeContractsCount = contracts.stream()
                .filter(c -> "ACTIVE".equalsIgnoreCase(c.getContractStatus()) || "SIGNED".equalsIgnoreCase(c.getContractStatus()))
                .count();
        BigDecimal committedCompensation = contracts.stream()
                .filter(c -> !"TERMINATED".equalsIgnoreCase(c.getContractStatus()))
                .map(ArtistContract::getCompensationAmount).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> financialSummary = new LinkedHashMap<>();
        financialSummary.put("subscriptionPaidInr", subscriptionPaid);
        financialSummary.put("expensesPaidInr", expensesPaid);
        financialSummary.put("expensesPendingInr", expensesPending);
        financialSummary.put("activeContractsCount", activeContractsCount);
        financialSummary.put("committedCompensationInr", committedCompensation);

        return Map.of(
                "actorReport", actorReport,
                "projectReport", projectReport,
                "auditionReport", auditionReport,
                "selectionReport", selectionReport,
                "monthlyActivity", monthlyActivity,
                "financialSummary", financialSummary
        );
    }

    private void assignProjectLinks(CastingTeamMember tm, String csvIds, Long companyId) {
        if (csvIds == null || csvIds.isBlank()) {
            tm.setAssignedProjectIds("");
            tm.setAssignedProjectNames("");
            return;
        }
        List<Long> validIds = new ArrayList<>();
        List<String> validNames = new ArrayList<>();
        for (String part : csvIds.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) continue;
            try {
                Long pid = Long.valueOf(trimmed);
                projectRepo.findByIdAndCompanyId(pid, companyId).ifPresent(p -> {
                    validIds.add(p.getId());
                    validNames.add(p.getProjectTitle());
                });
            } catch (NumberFormatException ignored) { }
        }
        tm.setAssignedProjectIds(validIds.stream().map(String::valueOf).collect(Collectors.joining(",")));
        tm.setAssignedProjectNames(String.join(", ", validNames));
    }

    private Map<String, Object> toAuditionMap(AuditionSchedule au, CastingProject p, ArtistProfile a) {
        return toAuditionMap(au, p, a, profTypeHelper.loadRoleByEmail());
    }

    private Map<String, Object> toAuditionMap(AuditionSchedule au, CastingProject p, ArtistProfile a, Map<String, UserRole> roleByEmail) {
        ProjectApplication linkedApp = (au.getApplicationId() != null
                ? appRepo.findById(au.getApplicationId())
                : appRepo.findFirstByProjectIdAndArtistIdOrderByIdDesc(au.getProjectId(), au.getArtistId())).orElse(null);
        ActorOffer linkedOffer = linkedApp != null
                ? offerRepo.findByApplicationId(linkedApp.getId()).orElse(null)
                : null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", au.getId());
        m.put("projectId", au.getProjectId());
        m.put("projectTitle", p != null ? p.getProjectTitle() : "Project #" + au.getProjectId());
        m.put("artistId", au.getArtistId());
        m.put("artistName", a != null ? a.getFullName() : "Artist #" + au.getArtistId());
        m.put("artistCategory", a != null ? a.getCategory() : "");
        m.put("professionalType", profTypeHelper.resolveType(a, roleByEmail));
        m.put("artistCity", a != null ? a.getCity() : "");
        m.put("artistAvatar", a != null ? a.getAvatarUrl() : "/assets/images/cat-actor.jpg");
        boolean sentViaFrInvite = false;
        if (frInviteRepo != null && p != null && p.getSourceFaceRequestId() != null && au.getArtistId() != null) {
            sentViaFrInvite = frInviteRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(p.getSourceFaceRequestId()).stream()
                    .anyMatch(inv -> inv.getArtist() != null && au.getArtistId().equals(inv.getArtist().getId()));
        }
        boolean sentByCc = (au.getApplicationId() == null) || sentViaFrInvite;
        m.put("directApplicationId", au.getApplicationId());
        m.put("sentByCc", sentByCc);
        m.put("applicationId", linkedApp != null ? linkedApp.getId() : au.getApplicationId());
        m.put("applicationStatus", linkedApp != null ? linkedApp.getStatus() : null);
        m.put("assignedRole", linkedApp != null && linkedApp.getAssignedRole() != null ? linkedApp.getAssignedRole() : au.getRoleName());
        m.put("backupCandidate", linkedApp != null && linkedApp.isBackupCandidate());
        m.put("offerId", linkedOffer != null ? linkedOffer.getId() : null);
        m.put("offerStatus", linkedOffer != null ? linkedOffer.getStatus() : null);
        m.put("roleName", au.getRoleName());
        m.put("auditionMode", au.getAuditionMode());
        m.put("auditionDate", au.getAuditionDate());
        m.put("auditionTime", au.getAuditionTime());
        m.put("locationOrLink", au.getLocationOrLink());
        m.put("invitationMessage", au.getInvitationMessage());
        m.put("invitationSent", au.isInvitationSent());
        m.put("auditionVideoUrl", au.getAuditionVideoUrl());
        m.put("status", au.getStatus());
        m.put("rating", au.getRating());
        m.put("feedback", au.getFeedback());
        m.put("shareEvaluationWithActor", au.isShareEvaluationWithActor());
        m.put("rescheduleRequestedDate", au.getRescheduleRequestedDate());
        m.put("rescheduleRequestedTime", au.getRescheduleRequestedTime());
        m.put("rescheduleReason", au.getRescheduleReason());
        m.put("createdAt", au.getCreatedAt());
        m.put("updatedAt", au.getUpdatedAt());
        return m;
    }

    private Map<String, Object> toOfferMap(ActorOffer o, CastingProject p, ArtistProfile a, ArtistContract c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("companyId", o.getCompanyId());
        m.put("projectId", o.getProjectId());
        m.put("projectTitle", p != null ? p.getProjectTitle() : "Project #" + o.getProjectId());
        m.put("applicationId", o.getApplicationId());
        m.put("artistId", o.getArtistId());
        m.put("artistName", a != null ? a.getFullName() : "Artist #" + o.getArtistId());
        m.put("artistAvatar", a != null ? a.getAvatarUrl() : "/assets/images/cat-actor.jpg");
        m.put("roleName", o.getRoleName());
        m.put("roleDetails", o.getRoleDetails());
        m.put("remuneration", o.getRemuneration());
        m.put("remunerationBasis", o.getRemunerationBasis());
        m.put("shootingDates", o.getShootingDates());
        m.put("shootingStartDate", o.getShootingStartDate() != null ? o.getShootingStartDate().toString() : "");
        m.put("shootingEndDate", o.getShootingEndDate() != null ? o.getShootingEndDate().toString() : "");
        m.put("selectedShootingDates", o.getSelectedShootingDates() != null ? o.getSelectedShootingDates() : "");
        m.put("workingConditions", o.getWorkingConditions());
        m.put("offerMessage", o.getOfferMessage());
        m.put("status", o.getStatus());
        m.put("actorNote", o.getActorNote());
        m.put("respondedAt", o.getRespondedAt());
        m.put("contractId", c != null ? c.getId() : null);
        m.put("contractStatus", c != null ? c.getContractStatus() : null);
        m.put("documentPath", c != null ? c.getDocumentPath() : null);
        return m;
    }

    private Map<String, Object> toContractMap(ArtistContract c, CastingProject p, ArtistProfile a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("projectId", c.getProjectId());
        m.put("projectTitle", p != null ? p.getProjectTitle() : "Project #" + c.getProjectId());
        m.put("companyName", p != null && p.getCastingCompanyName() != null ? p.getCastingCompanyName() : "Casting Production");
        m.put("artistId", c.getArtistId());
        m.put("artistName", a != null ? a.getFullName() : "Artist #" + c.getArtistId());
        m.put("artistCategory", a != null ? a.getCategory() : "");
        m.put("artistAvatar", a != null ? a.getAvatarUrl() : "/assets/images/cat-actor.jpg");
        m.put("roleName", c.getRoleName());
        m.put("contractTitle", c.getContractTitle());
        m.put("compensationAmount", c.getCompensationAmount());
        m.put("paymentTerms", c.getPaymentTerms());
        m.put("contractStatus", c.getContractStatus());
        m.put("startDate", c.getStartDate());
        m.put("endDate", c.getEndDate());
        m.put("documentPath", c.getDocumentPath());
        m.put("notes", c.getNotes());
        m.put("applicationId", c.getApplicationId());
        m.put("offerId", c.getOfferId());
        m.put("workingConditions", c.getWorkingConditions());
        m.put("shootingDates", c.getShootingDates());
        m.put("selectedShootingDates", c.getSelectedShootingDates());
        m.put("actorSignedAt", c.getActorSignedAt());
        m.put("actorSignatureName", c.getActorSignatureName());
        m.put("actorSignatureData", c.getActorSignatureData());
        m.put("createdAt", c.getCreatedAt());
        return m;
    }

    private Map<String, Object> toExpenseMap(ProductionExpense e, CastingProject p, ArtistProfile a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("projectId", e.getProjectId());
        m.put("projectTitle", p != null ? p.getProjectTitle() : "General Casting");
        m.put("artistId", e.getArtistId());
        m.put("artistName", a != null ? a.getFullName() : null);
        m.put("category", e.getCategory());
        m.put("title", e.getTitle());
        m.put("amountInr", e.getAmountInr());
        m.put("paymentStatus", e.getPaymentStatus());
        m.put("paymentMethod", e.getPaymentMethod());
        m.put("expenseDate", e.getExpenseDate());
        m.put("notes", e.getNotes());
        m.put("createdAt", e.getCreatedAt());
        return m;
    }

    private Map<String, Object> toCompactProject(CastingProject p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("projectTitle", p.getProjectTitle() != null ? p.getProjectTitle() : "Untitled Project");
        m.put("targetCategory", p.getTargetCategory() != null ? p.getTargetCategory() : "Actor");
        m.put("status", p.getStatus() != null ? p.getStatus() : "ACTIVE");
        boolean fromFr = p.getSourceFaceRequestId() != null || "FACE_REQUEST".equalsIgnoreCase(p.getProjectSource());
        m.put("projectSource", fromFr ? "FACE_REQUEST" : "LEGACY_CC");
        m.put("sourceFaceRequestId", p.getSourceFaceRequestId());
        m.put("workflowStatus", p.getWorkflowStatus() != null ? p.getWorkflowStatus() : p.getStatus());
        m.put("productionHouseName", p.getProductionHouseName());
        m.put("productionHouseVerified", p.isProductionHouseVerified());
        if (actingReqRepo != null) {
            m.put("characters", actingReqRepo.findByProjectIdOrderByIdAsc(p.getId()).stream().map(r -> {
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
                return cm;
            }).toList());
        } else {
            m.put("characters", List.of());
        }
        return m;
    }

    private Map<String, Object> toCompactArtist(ArtistProfile a) {
        return toCompactArtist(a, profTypeHelper.loadRoleByEmail());
    }

    private Map<String, Object> toCompactArtist(ArtistProfile a, Map<String, UserRole> roleByEmail) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("fullName", a.getFullName());
        m.put("category", a.getCategory());
        m.put("professionalType", profTypeHelper.resolveType(a, roleByEmail));
        m.put("city", a.getCity());
        m.put("avatarUrl", a.getAvatarUrl());
        m.put("profileVerified", a.isProfileVerified());
        return m;
    }

    private Set<Long> getUnlockedContactIds(Long companyId) {
        return historyRepo.findByCompanyIdAndViewTypeOrderByViewedAtDesc(companyId, "CONTACT_VIEW")
                .stream().map(ContactPortfolioHistory::getArtistId).collect(Collectors.toSet());
    }

    private Set<Long> getSavedArtistIds(Long companyId) {
        return folderItemRepo.findByCompanyIdOrderBySavedAtDesc(companyId)
                .stream().map(ArtistFolderItem::getArtistId).collect(Collectors.toSet());
    }

    private Long parseLong(Object val) {
        if (val == null) return null;
        String s = String.valueOf(val).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return null;
        return Long.valueOf(s);
    }

    private BigDecimal parseDecimal(Object val, BigDecimal fallback) {
        if (val == null) return fallback;
        String s = String.valueOf(val).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return fallback;
        return new BigDecimal(s);
    }

    private LocalDate parseDate(Object val, LocalDate fallback) {
        if (val == null) return fallback;
        String s = String.valueOf(val).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return fallback;
        return LocalDate.parse(s);
    }

    private String str(Object val, String fallback) {
        if (val == null) return fallback;
        String s = String.valueOf(val).trim();
        return s.isEmpty() || "null".equalsIgnoreCase(s) ? fallback : s;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 6) return "+91 ******";
        return phone.substring(0, 6) + "*****";
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "****@hidden";
        int idx = email.indexOf('@');
        return email.substring(0, Math.min(3, idx)) + "****" + email.substring(idx);
    }

    private String cleanCell(String value) {
        if (value == null) return "";
        return value.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }
}
