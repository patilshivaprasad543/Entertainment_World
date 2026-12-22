package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.AuditionSchedule;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.AuditionScheduleRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.service.FileStorageService;
import in.sp.main.service.NotificationService;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FaceRequestWorkflowService {

    public static final Path REF_FILES_DIR = Paths.get("uploads", "face-request-refs").toAbsolutePath().normalize();
    private static final Set<String> ACTIVE_REQUEST_STATUSES = Set.of(
            "SENT", "ACCEPTED", "CASTING_CALL_LIVE", "AUDITIONS_IN_PROGRESS",
            "PROFILES_SHARED", "CONFIRMATION_SENT", "BOOKING_IN_PROGRESS"
    );
    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<Map<String, Object>>> LIST_MAP_TYPE = new TypeReference<>() {};
    private static final TypeReference<List<String>> LIST_STR_TYPE = new TypeReference<>() {};

    private final ProductionHouseVerificationService phVerificationService;
    private final ProductionHouseRepository phRepo;
    private final CastingCompanyRepository companyRepo;
    private final ArtistProfileRepository artistRepo;
    private final AuditionScheduleRepository auditionScheduleRepo;
    private final FaceRequestRepository faceRequestRepo;
    private final CastingCharacterRepository charRepo;
    private final AuditionRepository auditionRepo;
    private final ShortlistedProfileRepository shortlistRepo;
    private final MessageRepository messageRepo;
    private final NotificationRepository notifRepo;
    private final NotificationService companyNotifService;
    private final FileStorageService fileStorageService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProductionProjectRepository prodProjectRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProjectProofRepository projectProofRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AgreementRepository agreementRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private VendorNotificationRepository vendorNotifRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PaymentRequestRepository paymentRequestRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ActorPaymentRepository actorPaymentRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ActivityLogRepository activityLogRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private FaceRequestMessagingService messagingService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CastingCallPostRepository castingCallRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AuditionInviteRepository inviteRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CastingCallApplicationRepository applicationRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProductionConfirmationRepository confirmationRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private BookingOfferRepository bookingOfferRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private in.sp.main.repository.CastingProjectRepository castingProjectRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private FaceRequestCastingProjectSyncService projectSyncService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UserAccountRepository userAccountRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProfessionalVideoRepository professionalVideoRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private in.sp.main.repository.ProjectApplicationRepository projectApplicationRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private EventProfessionalBookingRepository eventBookingRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private FaceRequestExtendedService extendedService;

    public FaceRequestWorkflowService(
            ProductionHouseVerificationService phVerificationService,
            ProductionHouseRepository phRepo,
            CastingCompanyRepository companyRepo,
            ArtistProfileRepository artistRepo,
            AuditionScheduleRepository auditionScheduleRepo,
            FaceRequestRepository faceRequestRepo,
            CastingCharacterRepository charRepo,
            AuditionRepository auditionRepo,
            ShortlistedProfileRepository shortlistRepo,
            MessageRepository messageRepo,
            NotificationRepository notifRepo,
            NotificationService companyNotifService,
            FileStorageService fileStorageService
    ) {
        this.phVerificationService = phVerificationService;
        this.phRepo = phRepo;
        this.companyRepo = companyRepo;
        this.artistRepo = artistRepo;
        this.auditionScheduleRepo = auditionScheduleRepo;
        this.faceRequestRepo = faceRequestRepo;
        this.charRepo = charRepo;
        this.auditionRepo = auditionRepo;
        this.shortlistRepo = shortlistRepo;
        this.messageRepo = messageRepo;
        this.notifRepo = notifRepo;
        this.companyNotifService = companyNotifService;
        this.fileStorageService = fileStorageService;
    }

    // ==================== PRODUCTION HOUSE OVERVIEW & CASTING DISCOVERY ====================

    @Transactional(readOnly = true)
    public Map<String, Object> getProductionHouseOverview(UserAccount user) {
        ProductionHouse ph = phVerificationService.requireForUser(user);
        List<FaceRequest> allReqs = faceRequestRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId());
        List<ShortlistedProfile> sharedProfiles = shortlistRepo
                .findByFaceRequestProductionHouseIdAndSharedWithProductionHouseTrueOrderBySharedAtDescIdDesc(ph.getId());

        long activeRequests = allReqs.stream()
                .filter(r -> ACTIVE_REQUEST_STATUSES.contains(upper(r.getStatus())))
                .count();
        long pendingRequests = allReqs.stream()
                .filter(r -> "SENT".equalsIgnoreCase(r.getStatus()))
                .count();
        long confirmedActors = sharedProfiles.stream()
                .filter(sp -> "SELECTED".equalsIgnoreCase(sp.getPhDecision()))
                .count();
        long unreadNotifs = notifRepo.countByProductionHouseIdAndRecipientRoleAndReadFlagFalse(ph.getId(), "PRODUCTION_HOUSE");
        if (vendorNotifRepo != null && ph.getUserAccount() != null) {
            unreadNotifs += vendorNotifRepo.findByRecipientOrderByCreatedAtDesc(ph.getUserAccount()).stream()
                    .filter(vn -> !vn.isReadFlag())
                    .count();
        }
        long movieProjectsCount = prodProjectRepo != null
                ? prodProjectRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId()).size()
                : 0L;

        Map<String, Object> kpis = new LinkedHashMap<>();
        kpis.put("myMovieProjects", movieProjectsCount);
        kpis.put("activeProjects", activeRequests);
        kpis.put("pendingRequests", pendingRequests);
        kpis.put("shortlistedProfilesReceived", sharedProfiles.size());
        kpis.put("confirmedActors", confirmedActors);
        kpis.put("unreadNotifications", unreadNotifs);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("productionHouse", phVerificationService.toDetailMap(ph));
        out.put("kpis", kpis);
        out.put("recentRequests", allReqs.stream().limit(5).map(this::toFaceRequestSummary).toList());
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findCastingCompanies(String q, String city, String language, String minExperienceYears, String workType) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        String cityFilter = city == null ? "" : city.trim().toLowerCase(Locale.ROOT);
        String langFilter = language == null ? "" : language.trim().toLowerCase(Locale.ROOT);
        String workFilter = workType == null ? "" : workType.trim().toLowerCase(Locale.ROOT);
        Integer minYears = parseIntOrNull(minExperienceYears);
        int currentYear = LocalDate.now().getYear();

        return companyRepo.findAll().stream()
                .filter(c -> "Approved".equalsIgnoreCase(c.getAccountStatus())
                        && !"Suspended".equalsIgnoreCase(c.getAccountSuspension()))
                .filter(c -> cityFilter.isEmpty() || safeLower(c.getCity()).contains(cityFilter) || safeLower(c.getState()).contains(cityFilter))
                .filter(c -> workFilter.isEmpty() || safeLower(c.getProjectTypesInterest()).contains(workFilter)
                        || safeLower(c.getCompanyDescription()).contains(workFilter)
                        || safeLower(c.getOrganizationType()).contains(workFilter))
                .filter(c -> langFilter.isEmpty() || safeLower(c.getCompanyDescription()).contains(langFilter)
                        || safeLower(c.getTalentSought()).contains(langFilter))
                .filter(c -> {
                    if (minYears == null || minYears <= 0) return true;
                    if (c.getYearEstablished() == null) return false;
                    return (currentYear - c.getYearEstablished()) >= minYears;
                })
                .filter(c -> needle.isEmpty()
                        || safeLower(c.getCompanyName()).contains(needle)
                        || safeLower(c.getCity()).contains(needle)
                        || safeLower(c.getProjectTypesInterest()).contains(needle)
                        || safeLower(c.getCompanyDescription()).contains(needle)
                        || safeLower(c.getOrganizationType()).contains(needle))
                .map(c -> toSafeCastingCompanyProfile(c, currentYear))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getCastingCompanyProfile(Long companyId) {
        CastingCompany c = companyRepo.findById(companyId)
                .filter(cc -> "Approved".equalsIgnoreCase(cc.getAccountStatus()) && !"Suspended".equalsIgnoreCase(cc.getAccountSuspension()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting Company not found."));
        return toSafeCastingCompanyProfile(c, LocalDate.now().getYear());
    }

    // ==================== PRODUCTION HOUSE FACE REQUESTS (GATED: APPROVED ONLY) ====================

    @Transactional
    public List<Map<String, Object>> createFaceRequests(
            UserAccount user,
            Map<String, Object> payload,
            List<MultipartFile> referenceFiles
    ) {
        // Strict server-side check: ONLY Approved, non-suspended Production Houses can create Face Requests
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(user);

        String projectName = reqStr(str(payload.get("projectName")), "Project name is required.");
        String projectType = reqStr(str(payload.get("projectType")), "Project type (Film, Web Series, or Ad) is required.");
        String synopsis = trimOrNull(str(payload.get("synopsis")));
        String language = trimOrNull(str(payload.get("language")));
        String shootLocation = trimOrNull(str(payload.get("shootLocation")));
        LocalDate auditionStart = parseDateOrNull(str(payload.get("auditionStartDate")));
        LocalDate auditionEnd = parseDateOrNull(str(payload.get("auditionEndDate")));
        LocalDate shootStart = parseDateOrNull(str(payload.get("shootStartDate")));
        LocalDate shootEnd = parseDateOrNull(str(payload.get("shootEndDate")));
        String notes = trimOrNull(str(payload.get("notes")));

        List<Long> companyIds = parseLongList(payload.get("castingCompanyIds"));
        if (companyIds.isEmpty()) {
            Long singleId = parseLongOrNull(payload.get("castingCompanyId"));
            if (singleId != null) companyIds = List.of(singleId);
        }
        if (companyIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select at least one Casting Company.");
        }

        Object rawCharsObj = payload.get("characters") != null ? payload.get("characters") : payload.get("charactersJson");
        List<Map<String, Object>> charsRaw = parseCharList(rawCharsObj);
        if (charsRaw.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please add at least one character requirement.");
        }

        String defaultRefVis = upper(str(payload.get("referenceVisibility")));
        if (!"PUBLIC".equals(defaultRefVis)) defaultRefVis = "PRIVATE_SELECTED_ONLY";
        List<String> perFileVis = parseStrList(str(payload.get("referenceVisibilitiesJson")));
        List<Map<String, Object>> storedRefs = storeReferenceFilesMeta(referenceFiles, defaultRefVis, perFileVis);
        String refJson = toJsonSafe(storedRefs);

        List<Map<String, Object>> created = new ArrayList<>();
        for (Long ccId : companyIds) {
            CastingCompany company = companyRepo.findById(ccId)
                    .filter(cc -> "Approved".equalsIgnoreCase(cc.getAccountStatus()) && !"Suspended".equalsIgnoreCase(cc.getAccountSuspension()))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Selected Casting Company #" + ccId + " is unavailable."));

            FaceRequest fr = new FaceRequest();
            fr.setRequestCode("FR-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT));
            fr.setProductionHouse(ph);
            fr.setCastingCompany(company);
            fr.setProjectName(projectName);
            fr.setProjectType(projectType);
            fr.setSynopsis(synopsis);
            fr.setLanguage(language);
            fr.setShootLocation(shootLocation);
            fr.setAuditionStartDate(auditionStart);
            fr.setAuditionEndDate(auditionEnd);
            fr.setShootStartDate(shootStart);
            fr.setShootEndDate(shootEnd);
            fr.setReferenceFilesJson(refJson);
            fr.setNotes(notes);
            fr.setStatus("SENT");
            fr.setCreatedAt(LocalDateTime.now());
            fr.setUpdatedAt(LocalDateTime.now());
            fr = faceRequestRepo.save(fr);

            for (Map<String, Object> chMap : charsRaw) {
                CastingCharacter ch = new CastingCharacter();
                ch.setFaceRequest(fr);
                ch.setName(reqStr(str(chMap.get("name")), "Character name is required."));
                ch.setRoleDescription(trimOrNull(str(chMap.get("roleDescription"))));
                ch.setGender(notBlank(str(chMap.get("gender"))) ? str(chMap.get("gender")).trim() : "Any");
                Integer aMin = parseIntOrNull(str(chMap.get("ageMin")));
                Integer aMax = parseIntOrNull(str(chMap.get("ageMax")));
                ch.setAgeMin(aMin != null ? aMin : 18);
                ch.setAgeMax(aMax != null ? aMax : 45);
                ch.setLanguage(trimOrNull(str(chMap.get("language"))));
                ch.setLookOrSkills(trimOrNull(str(chMap.get("lookOrSkills"))));
                Integer count = parseIntOrNull(str(chMap.get("actorsNeeded")));
                ch.setActorsNeeded(count != null && count > 0 ? count : 1);
                ch.setBudgetPerActor(parseBigDecimalOrNull(chMap.get("budgetPerActor")));
                ch.setBudgetNote(trimOrNull(str(chMap.get("budgetNote"))));
                charRepo.save(ch);
            }

            companyNotifService.notifyCompany(
                    company.getId(),
                    company.getCompanyEmail(),
                    "New Face Request: " + fr.getProjectName(),
                    ph.getCompanyName() + " sent a Face Request (" + fr.getProjectType() + ") with " + charsRaw.size() + " character(s)."
            );

            if (messagingService != null) {
                messagingService.ensurePcCcThread(fr);
                messagingService.postSystemMessage(fr, "Face Request created by " + ph.getCompanyName() + " and sent to " + company.getCompanyName() + ".");
            }

            created.add(toFaceRequestDetail(fr, true));
        }

        return created;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listProductionHouseRequests(UserAccount user, String statusFilter) {
        ProductionHouse ph = phVerificationService.requireForUser(user);
        String st = statusFilter == null ? "ALL" : statusFilter.trim().toUpperCase(Locale.ROOT);
        return faceRequestRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId()).stream()
                .filter(fr -> "ALL".equals(st) || st.equalsIgnoreCase(fr.getStatus()))
                .map(fr -> toFaceRequestDetail(fr, true))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listSharedProfilesForProductionHouse(UserAccount user, Long requestId) {
        ProductionHouse ph = phVerificationService.requireForUser(user);
        List<ShortlistedProfile> rows;
        if (requestId != null) {
            FaceRequest fr = faceRequestRepo.findByIdAndProductionHouseId(requestId, ph.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
            rows = shortlistRepo.findByFaceRequestIdAndSharedWithProductionHouseTrueOrderBySharedAtDescIdDesc(fr.getId());
        } else {
            rows = shortlistRepo.findByFaceRequestProductionHouseIdAndSharedWithProductionHouseTrueOrderBySharedAtDescIdDesc(ph.getId());
        }
        return rows.stream().map(sp -> toShortlistedProfileMap(sp, true)).toList();
    }

    @Transactional
    public Map<String, Object> decideShortlistedProfile(UserAccount user, Long shortlistId, String decisionRaw, String note) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(user);
        ShortlistedProfile sp = shortlistRepo.findById(shortlistId)
                .filter(item -> item.getFaceRequest().getProductionHouse().getId().equals(ph.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shortlisted profile not found."));
        if (!sp.isSharedWithProductionHouse()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This profile has not been shared by the Casting Company yet.");
        }

        String decision = upper(decisionRaw);
        if ("SELECT".equals(decision)) decision = "SELECTED";
        else if ("REJECT".equals(decision)) decision = "REJECTED";
        else if ("REQUEST_MORE".equals(decision) || "ASK_MORE".equals(decision)) decision = "MORE_REQUESTED";
        if (!Set.of("SELECTED", "REJECTED", "HOLD", "MORE_REQUESTED").contains(decision)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Decision must be SELECT, REJECT, HOLD, or REQUEST_MORE.");
        }

        sp.setPhDecision(decision);
        sp.setPhNotes(trimOrNull(note));
        sp.setDecidedAt(LocalDateTime.now());
        if ("SELECTED".equals(decision)) {
            sp.setConfirmationSent(true);
        }
        sp = shortlistRepo.save(sp);

        FaceRequest fr = sp.getFaceRequest();
        if ("SELECTED".equals(decision) && confirmationRepo != null) {
            ProductionConfirmation conf = confirmationRepo
                    .findFirstByFaceRequestIdAndShortlistedProfileId(fr.getId(), sp.getId())
                    .orElseGet(ProductionConfirmation::new);
            conf.setFaceRequest(fr);
            conf.setProjectId(sp.getProjectId());
            conf.setShortlistedProfile(sp);
            conf.setCharacter(sp.getCharacter());
            conf.setArtist(sp.getArtist());
            if (conf.getConfirmedAdvanceAmount() == null) {
                conf.setConfirmedAdvanceAmount(sp.getAgreedAdvanceAmount() != null
                        ? sp.getAgreedAdvanceAmount()
                        : sp.getCharacter().getBudgetPerActor());
            }
            if (notBlank(note)) conf.setNotes(note.trim());
            if (conf.getStatus() == null || "CANCELLED".equalsIgnoreCase(conf.getStatus())) {
                conf.setStatus("CONFIRMED");
            }
            conf.setSentToCastingAt(LocalDateTime.now());
            confirmationRepo.save(conf);
        }
        if ("MORE_REQUESTED".equals(decision) && "PROFILES_SHARED".equalsIgnoreCase(fr.getStatus())) {
            fr.setStatus("AUDITIONS_IN_PROGRESS");
            fr.setUpdatedAt(LocalDateTime.now());
            faceRequestRepo.save(fr);
        }
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }

        CastingCompany cc = fr.getCastingCompany();
        companyNotifService.notifyCompany(
                cc.getId(),
                cc.getCompanyEmail(),
                "Profile Update: " + sp.getArtist().getFullName(),
                ph.getCompanyName() + " marked " + sp.getArtist().getFullName() + " (" + sp.getCharacter().getName()
                        + ") as " + decision + (notBlank(note) ? ". Note: " + note.trim() : ".")
        );

        return toShortlistedProfileMap(sp, true);
    }

    @Transactional
    public Map<String, Object> requestMoreProfilesForRequest(UserAccount user, Long requestId, String note) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(user);
        FaceRequest fr = faceRequestRepo.findByIdAndProductionHouseId(requestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        fr.setStatus("AUDITIONS_IN_PROGRESS");
        fr.setUpdatedAt(LocalDateTime.now());
        faceRequestRepo.save(fr);
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }

        if (messagingService != null) {
            messagingService.postSystemMessage(fr, ph.getCompanyName() + " requested more profiles" + (notBlank(note) ? ": " + note.trim() : "."));
        } else {
            Message msg = new Message();
            msg.setFaceRequest(fr);
            msg.setSenderRole("PRODUCTION_HOUSE");
            msg.setSenderName(ph.getCompanyName());
            msg.setBody("Requested more profiles" + (notBlank(note) ? ": " + note.trim() : " for review."));
            messageRepo.save(msg);
        }

        companyNotifService.notifyCompany(
                fr.getCastingCompany().getId(),
                fr.getCastingCompany().getCompanyEmail(),
                "More Profiles Requested: " + fr.getProjectName(),
                ph.getCompanyName() + " requested additional profiles for '" + fr.getProjectName() + "'."
        );
        return toFaceRequestDetail(fr, true);
    }

    @Transactional
    public Map<String, Object> markCompletedByProductionHouse(UserAccount user, Long requestId) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(user);
        FaceRequest fr = faceRequestRepo.findByIdAndProductionHouseId(requestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        fr.setStatus("COMPLETED");
        if (fr.getCompletedAt() == null) fr.setCompletedAt(LocalDateTime.now());
        fr.setUpdatedAt(LocalDateTime.now());
        faceRequestRepo.save(fr);
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }
        if (messagingService != null) {
            messagingService.postSystemMessage(fr, "Request marked COMPLETED by " + ph.getCompanyName() + ". Messaging thread is now read-only.");
        }
        companyNotifService.notifyCompany(
                fr.getCastingCompany().getId(),
                fr.getCastingCompany().getCompanyEmail(),
                "Face Request Completed: " + fr.getProjectName(),
                ph.getCompanyName() + " marked Face Request '" + fr.getProjectName() + "' as COMPLETED."
        );
        return toFaceRequestDetail(fr, true);
    }

    @Transactional
    public Map<String, Object> updateFaceRequestByProductionHouse(UserAccount user, Long requestId, Map<String, Object> body) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(user);
        FaceRequest fr = faceRequestRepo.findByIdAndProductionHouseId(requestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        String st = upper(fr.getStatus());
        if ("REJECTED".equals(st) || "CANCELLED".equals(st) || "COMPLETED".equals(st)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot edit a " + st + " Face Request.");
        }
        if (body != null) {
            if (body.containsKey("projectName") && notBlank(str(body.get("projectName")))) fr.setProjectName(str(body.get("projectName")).trim());
            if (body.containsKey("projectType") && notBlank(str(body.get("projectType")))) fr.setProjectType(str(body.get("projectType")).trim());
            if (body.containsKey("synopsis")) fr.setSynopsis(trimOrNull(str(body.get("synopsis"))));
            if (body.containsKey("language")) fr.setLanguage(trimOrNull(str(body.get("language"))));
            if (body.containsKey("shootLocation")) fr.setShootLocation(trimOrNull(str(body.get("shootLocation"))));
            if (body.containsKey("notes")) fr.setNotes(trimOrNull(str(body.get("notes"))));
            if (body.containsKey("auditionStartDate")) fr.setAuditionStartDate(parseDateOrNull(str(body.get("auditionStartDate"))));
            if (body.containsKey("auditionEndDate")) fr.setAuditionEndDate(parseDateOrNull(str(body.get("auditionEndDate"))));
            if (body.containsKey("shootStartDate")) fr.setShootStartDate(parseDateOrNull(str(body.get("shootStartDate"))));
            if (body.containsKey("shootEndDate")) fr.setShootEndDate(parseDateOrNull(str(body.get("shootEndDate"))));
        }
        fr.setUpdatedAt(LocalDateTime.now());
        fr = faceRequestRepo.save(fr);
        if (projectSyncService != null) {
            projectSyncService.markUpdatedByProductionHouse(fr);
        }
        companyNotifService.notifyCompany(
                fr.getCastingCompany().getId(),
                fr.getCastingCompany().getCompanyEmail(),
                "Updated by Production Company: " + fr.getProjectName(),
                ph.getCompanyName() + " updated details for Face Request '" + fr.getProjectName() + "'."
        );
        if (messagingService != null) {
            messagingService.postSystemMessage(fr, "Updated by Production Company (" + ph.getCompanyName() + ").");
        }
        return toFaceRequestDetail(fr, true);
    }

    // ==================== CASTING COMPANY FACE REQUEST WORKFLOW ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listRequestsForCastingCompany(CastingCompany company, String statusFilter) {
        String st = statusFilter == null ? "ALL" : statusFilter.trim().toUpperCase(Locale.ROOT);
        return faceRequestRepo.findByCastingCompanyIdOrderByCreatedAtDescIdDesc(company.getId()).stream()
                .filter(fr -> "ALL".equals(st) || st.equalsIgnoreCase(fr.getStatus()))
                .map(fr -> toFaceRequestDetail(fr, false))
                .toList();
    }

    @Transactional
    public Map<String, Object> markViewedByCastingCompany(CastingCompany company, Long requestId) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        if (fr.getCastingViewedAt() == null) {
            LocalDateTime now = LocalDateTime.now();
            fr.setCastingViewedAt(now);
            fr.setCastingViewedBy(company.getCompanyName());
            fr.setUpdatedAt(now);
            fr = faceRequestRepo.save(fr);
            phVerificationService.notifyProductionHouse(
                    fr.getProductionHouse(),
                    "Face Request Viewed: " + fr.getProjectName(),
                    company.getCompanyName() + " opened and reviewed your Face Request (" + fr.getRequestCode() + ").",
                    "FACE_REQUEST_VIEWED",
                    fr.getId()
            );
        }
        return toFaceRequestDetail(fr, false);
    }

    @Transactional
    public Map<String, Object> acceptOrRejectRequest(CastingCompany company, Long requestId, String actionRaw, String reason) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        String action = upper(actionRaw);
        LocalDateTime now = LocalDateTime.now();
        if (fr.getCastingViewedAt() == null) {
            fr.setCastingViewedAt(now);
            fr.setCastingViewedBy(company.getCompanyName());
        }
        fr.setCastingRespondedAt(now);
        if ("ACCEPT".equals(action) || "ACCEPTED".equals(action)) {
            fr.setStatus("ACCEPTED");
            fr.setRejectionReason(null);
            phVerificationService.notifyProductionHouse(
                    fr.getProductionHouse(),
                    "Face Request Accepted: " + fr.getProjectName(),
                    company.getCompanyName() + " accepted your Face Request for '" + fr.getProjectName() + "'.",
                    "FACE_REQUEST_ACCEPTED",
                    fr.getId()
            );
        } else if ("REJECT".equals(action) || "REJECTED".equals(action)) {
            String trimmedReason = trimOrNull(reason);
            if (trimmedReason == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rejection reason is required.");
            }
            fr.setStatus("REJECTED");
            fr.setRejectionReason(trimmedReason);
            phVerificationService.notifyProductionHouse(
                    fr.getProductionHouse(),
                    "Face Request Rejected: " + fr.getProjectName(),
                    company.getCompanyName() + " declined your Face Request for '" + fr.getProjectName() + "'. Reason: " + trimmedReason,
                    "FACE_REQUEST_REJECTED",
                    fr.getId()
            );
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action must be ACCEPT or REJECT.");
        }
        fr.setUpdatedAt(now);
        faceRequestRepo.save(fr);
        if (projectSyncService != null && "ACCEPTED".equalsIgnoreCase(fr.getStatus())) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }
        if ("ACCEPTED".equalsIgnoreCase(fr.getStatus()) && extendedService != null) {
            try {
                Map<String, Object> autoCall = new LinkedHashMap<>();
                autoCall.put("publishNow", true);
                autoCall.put("status", "LIVE");
                extendedService.createOrUpdateCastingCallPost(company, fr.getId(), autoCall);
                fr = faceRequestRepo.findById(fr.getId()).orElse(fr);
            } catch (Exception ex) {
                // Keep acceptance committed even if optional auto-publish fails
            }
        }
        if (messagingService != null) {
            String upperStatus = upper(fr.getStatus());
            messagingService.postSystemMessage(fr, "ACCEPTED".equals(upperStatus) || "CASTING_CALL_LIVE".equals(upperStatus)
                    ? "Request accepted by " + company.getCompanyName() + ". Project created & public Casting Call published."
                    : "Request declined by " + company.getCompanyName() + ": " + fr.getRejectionReason());
        }
        return toFaceRequestDetail(fr, false);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> searchActorsForCharacter(
            CastingCompany company,
            Long requestId,
            Long characterId,
            String q,
            String gender,
            Integer ageMin,
            Integer ageMax,
            String language,
            String city,
            String skills
    ) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        if ("SENT".equalsIgnoreCase(fr.getStatus()) || "REJECTED".equalsIgnoreCase(fr.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Accept the Face Request before searching actors.");
        }

        CastingCharacter ch = characterId != null
                ? charRepo.findByIdAndFaceRequestId(characterId, fr.getId()).orElse(null)
                : null;

        String gFilter = notBlank(gender) ? gender.trim() : (ch != null && notBlank(ch.getGender()) ? ch.getGender() : "Any");
        Integer minA = ageMin != null ? ageMin : (ch != null ? ch.getAgeMin() : null);
        Integer maxA = ageMax != null ? ageMax : (ch != null ? ch.getAgeMax() : null);
        String langFilter = safeLower(notBlank(language) ? language : (ch != null ? ch.getLanguage() : ""));
        String skillFilter = safeLower(notBlank(skills) ? skills : "");
        String cityFilter = safeLower(city);
        String needle = safeLower(q);

        return artistRepo.findAll().stream()
                .filter(a -> "Any".equalsIgnoreCase(gFilter) || gFilter.equalsIgnoreCase(a.getGender()))
                .filter(a -> minA == null || a.getAge() >= minA)
                .filter(a -> maxA == null || a.getAge() <= maxA)
                .filter(a -> langFilter.isEmpty() || safeLower(a.getLanguages()).contains(langFilter))
                .filter(a -> cityFilter.isEmpty() || safeLower(a.getCity()).contains(cityFilter))
                .filter(a -> skillFilter.isEmpty() || safeLower(a.getSkills()).contains(skillFilter)
                        || safeLower(a.getKeywords()).contains(skillFilter)
                        || safeLower(a.getCategory()).contains(skillFilter))
                .filter(a -> needle.isEmpty()
                        || safeLower(a.getFullName()).contains(needle)
                        || safeLower(a.getSkills()).contains(needle)
                        || safeLower(a.getLanguages()).contains(needle)
                        || safeLower(a.getCity()).contains(needle)
                        || safeLower(a.getCategory()).contains(needle))
                .map(this::toCastingActorMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> inviteActorToAudition(CastingCompany company, Long requestId, Map<String, Object> body) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        if ("SENT".equalsIgnoreCase(fr.getStatus()) || "REJECTED".equalsIgnoreCase(fr.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Accept the Face Request before inviting actors.");
        }
        Long charId = parseLongOrNull(body.get("characterId"));
        Long artistId = parseLongOrNull(body.get("artistId"));
        if (charId == null || artistId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "characterId and artistId are required.");
        }
        CastingCharacter ch = charRepo.findByIdAndFaceRequestId(charId, fr.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Character not found in this Face Request."));
        ArtistProfile artist = artistRepo.findById(artistId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Actor not found."));

        String mode = upper(str(body.get("auditionMode")));
        if (!"IN_PERSON".equals(mode) && !"SELF_TAPE".equals(mode)) {
            mode = "ONLINE".equals(mode) ? "SELF_TAPE" : ("OFFLINE".equals(mode) ? "IN_PERSON" : "SELF_TAPE");
        }
        LocalDate schedDate = parseDateOrNull(str(body.get("scheduledDate")));
        if (schedDate == null) schedDate = fr.getAuditionStartDate() != null ? fr.getAuditionStartDate() : LocalDate.now().plusDays(2);
        String schedTime = notBlank(str(body.get("scheduledTime"))) ? str(body.get("scheduledTime")).trim() : "11:00 AM";
        String instr = notBlank(str(body.get("locationOrInstructions")))
                ? str(body.get("locationOrInstructions")).trim()
                : ("SELF_TAPE".equals(mode) ? "Submit self-tape audition video (Free — zero actor fee)" : company.getCompanyAddress());

        Audition au = new Audition();
        au.setFaceRequest(fr);
        au.setCharacter(ch);
        au.setArtist(artist);
        au.setAuditionMode(mode);
        au.setScheduledDate(schedDate);
        au.setScheduledTime(schedTime);
        au.setLocationOrInstructions(instr);
        au.setStatus("INVITED");
        au.setNotes(trimOrNull(str(body.get("notes"))));
        au.setCreatedAt(LocalDateTime.now());
        au.setUpdatedAt(LocalDateTime.now());
        au = auditionRepo.save(au);

        // Zero-fee notification to Actor via existing NotificationService
        companyNotifService.notifyActor(
                artist,
                "Audition Invitation (" + fr.getProjectName() + ")",
                company.getCompanyName() + " invited you for '" + ch.getName() + "' (" + mode.replace('_', ' ')
                        + ") on " + schedDate + " at " + schedTime + ". Zero fee — completely free.",
                "FACE_REQUEST_AUDITION",
                au.getId()
        );

        if ("ACCEPTED".equalsIgnoreCase(fr.getStatus())) {
            fr.setStatus("AUDITIONS_IN_PROGRESS");
            if (fr.getAuditionsStartedAt() == null) fr.setAuditionsStartedAt(LocalDateTime.now());
            fr.setUpdatedAt(LocalDateTime.now());
            faceRequestRepo.save(fr);
            phVerificationService.notifyProductionHouse(
                    fr.getProductionHouse(),
                    "Auditions In Progress: " + fr.getProjectName(),
                    company.getCompanyName() + " started auditions for '" + fr.getProjectName() + "'.",
                    "FACE_REQUEST_AUDITIONS",
                    fr.getId()
            );
        }
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }

        return toAuditionMap(au);
    }

    @Transactional
    public Map<String, Object> recordAuditionResult(
            CastingCompany company,
            Long requestId,
            Long auditionId,
            Map<String, Object> body,
            MultipartFile selfTapeFile
    ) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        Audition au = auditionRepo.findByIdAndFaceRequestId(auditionId, fr.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audition record not found."));

        if (selfTapeFile != null && !selfTapeFile.isEmpty()) {
            au.setSelfTapeVideoUrl(fileStorageService.store(selfTapeFile, "reels"));
        } else if (notBlank(str(body.get("selfTapeVideoUrl")))) {
            au.setSelfTapeVideoUrl(str(body.get("selfTapeVideoUrl")).trim());
        }
        if (body.get("rating") != null) {
            Integer rating = parseIntOrNull(str(body.get("rating")));
            if (rating != null) au.setRating(Math.max(1, Math.min(5, rating)));
        }
        if (body.containsKey("notes")) {
            au.setNotes(trimOrNull(str(body.get("notes"))));
        }
        String nextStatus = upper(str(body.get("status")));
        if (Set.of("INVITED", "SUBMITTED", "COMPLETED", "NO_SHOW").contains(nextStatus)) {
            au.setStatus(nextStatus);
        } else if (notBlank(au.getSelfTapeVideoUrl())) {
            au.setStatus("COMPLETED");
        }
        au.setUpdatedAt(LocalDateTime.now());
        au = auditionRepo.save(au);
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }
        return toAuditionMap(au);
    }

    @Transactional
    public Map<String, Object> shortlistActor(CastingCompany company, Long requestId, Map<String, Object> body) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        Long charId = parseLongOrNull(body.get("characterId"));
        Long artistId = parseLongOrNull(body.get("artistId"));
        if (charId == null || artistId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "characterId and artistId are required.");
        }
        CastingCharacter ch = charRepo.findByIdAndFaceRequestId(charId, fr.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Character not found."));
        ArtistProfile artist = artistRepo.findById(artistId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Actor not found."));

        Audition linkedAudition = null;
        Long auditionId = parseLongOrNull(body.get("auditionId"));
        if (auditionId != null) {
            linkedAudition = auditionRepo.findByIdAndFaceRequestId(auditionId, fr.getId()).orElse(null);
        } else {
            linkedAudition = auditionRepo.findFirstByCharacterIdAndArtistIdOrderByIdDesc(ch.getId(), artist.getId()).orElse(null);
        }

        ShortlistedProfile sp = shortlistRepo.findFirstByCharacterIdAndArtistId(ch.getId(), artist.getId())
                .orElseGet(ShortlistedProfile::new);
        sp.setFaceRequest(fr);
        sp.setCharacter(ch);
        sp.setArtist(artist);
        if (linkedAudition != null) sp.setAudition(linkedAudition);
        if (notBlank(str(body.get("castingNotes")))) {
            sp.setCastingNotes(str(body.get("castingNotes")).trim());
        } else if (linkedAudition != null && notBlank(linkedAudition.getNotes())) {
            sp.setCastingNotes(linkedAudition.getNotes());
        }
        String vid = str(body.get("auditionVideoUrl"));
        if (notBlank(vid)) {
            sp.setAuditionVideoUrl(vid.trim());
        } else if (linkedAudition != null && notBlank(linkedAudition.getSelfTapeVideoUrl())) {
            sp.setAuditionVideoUrl(linkedAudition.getSelfTapeVideoUrl());
        } else if (notBlank(artist.getVideoUrl())) {
            sp.setAuditionVideoUrl(artist.getVideoUrl());
        }
        if (sp.getId() == null) {
            sp.setSharedWithProductionHouse(false);
            sp.setPhDecision("PENDING");
            sp.setCreatedAt(LocalDateTime.now());
        }
        sp = shortlistRepo.save(sp);
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }
        return toShortlistedProfileMap(sp, false);
    }

    @Transactional
    public Map<String, Object> shareShortlistedProfiles(CastingCompany company, Long requestId, List<Long> shortlistIds) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        if (shortlistIds == null || shortlistIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one shortlisted profile to share.");
        }
        // Server guard: block Send to Production before at least one audition is completed
        // (checks both Face Request auditions and linked CastingProject AuditionSchedule records)
        long completedAuditions = auditionRepo.countByFaceRequestIdAndStatusIgnoreCase(fr.getId(), "COMPLETED");
        if (completedAuditions <= 0 && castingProjectRepo != null && auditionScheduleRepo != null) {
            Long linkedProjectId = castingProjectRepo.findBySourceFaceRequestId(fr.getId())
                    .map(in.sp.main.entity.CastingProject::getId)
                    .orElse(null);
            if (linkedProjectId != null) {
                completedAuditions = auditionScheduleRepo.findByCompanyIdOrderByAuditionDateAscIdDesc(company.getId()).stream()
                        .filter(s -> linkedProjectId.equals(s.getProjectId()))
                        .filter(s -> "COMPLETED".equalsIgnoreCase(s.getStatus()))
                        .count();
            }
        }
        if (completedAuditions <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Blocked: Complete at least one audition before sending shortlisted profiles to Production.");
        }
        int sharedCount = 0;
        for (Long spId : shortlistIds) {
            ShortlistedProfile sp = shortlistRepo.findByIdAndFaceRequestId(spId, fr.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shortlisted profile #" + spId + " not found."));
            sp.setSharedWithProductionHouse(true);
            if (sp.getSharedAt() == null) sp.setSharedAt(LocalDateTime.now());
            shortlistRepo.save(sp);
            sharedCount++;
        }
        fr.setStatus("PROFILES_SHARED");
        if (fr.getProfilesSharedAt() == null) fr.setProfilesSharedAt(LocalDateTime.now());
        fr.setUpdatedAt(LocalDateTime.now());
        faceRequestRepo.save(fr);
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }

        if (messagingService != null) {
            messagingService.postSystemMessage(fr, "Profiles sent: " + company.getCompanyName()
                    + " shared " + sharedCount + " shortlisted profile(s) with Production.");
        }

        phVerificationService.notifyProductionHouse(
                fr.getProductionHouse(),
                "Shortlisted Profiles Shared: " + fr.getProjectName(),
                company.getCompanyName() + " shared " + sharedCount + " shortlisted profile(s) for '" + fr.getProjectName() + "'.",
                "PROFILES_SHARED",
                fr.getId()
        );

        return toFaceRequestDetail(fr, false);
    }

    @Transactional
    public Map<String, Object> markCompletedByCastingCompany(CastingCompany company, Long requestId) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        fr.setStatus("COMPLETED");
        if (fr.getCompletedAt() == null) fr.setCompletedAt(LocalDateTime.now());
        fr.setUpdatedAt(LocalDateTime.now());
        faceRequestRepo.save(fr);
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }
        if (messagingService != null) {
            messagingService.postSystemMessage(fr, "Request marked COMPLETED by " + company.getCompanyName() + ". Messaging thread is now read-only.");
        }
        phVerificationService.notifyProductionHouse(
                fr.getProductionHouse(),
                "Face Request Completed: " + fr.getProjectName(),
                company.getCompanyName() + " marked Face Request '" + fr.getProjectName() + "' as COMPLETED.",
                "FACE_REQUEST_COMPLETED",
                fr.getId()
        );
        return toFaceRequestDetail(fr, false);
    }

    // ==================== REQUEST-TIED MESSAGING & NOTIFICATIONS ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listMessagesForProductionHouse(UserAccount user, Long requestId) {
        ProductionHouse ph = phVerificationService.requireForUser(user);
        FaceRequest fr = faceRequestRepo.findByIdAndProductionHouseId(requestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        return messageRepo.findByFaceRequestIdOrderBySentAtAscIdAsc(fr.getId()).stream().map(this::toMessageMap).toList();
    }

    @Transactional
    public Map<String, Object> postMessageFromProductionHouse(UserAccount user, Long requestId, String bodyText) {
        ProductionHouse ph = phVerificationService.requireForUser(user);
        FaceRequest fr = faceRequestRepo.findByIdAndProductionHouseId(requestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        String text = reqStr(bodyText, "Message cannot be empty.");
        Message m = new Message();
        m.setFaceRequest(fr);
        m.setSenderRole("PRODUCTION_HOUSE");
        m.setSenderName(ph.getCompanyName());
        m.setBody(text);
        m.setSentAt(LocalDateTime.now());
        m = messageRepo.save(m);

        companyNotifService.notifyCompany(
                fr.getCastingCompany().getId(),
                fr.getCastingCompany().getCompanyEmail(),
                "Message on " + fr.getProjectName(),
                ph.getCompanyName() + ": " + (text.length() > 140 ? text.substring(0, 140) + "..." : text)
        );
        return toMessageMap(m);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listMessagesForCastingCompany(CastingCompany company, Long requestId) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        return messageRepo.findByFaceRequestIdOrderBySentAtAscIdAsc(fr.getId()).stream().map(this::toMessageMap).toList();
    }

    @Transactional
    public Map<String, Object> postMessageFromCastingCompany(CastingCompany company, Long requestId, String bodyText) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        String text = reqStr(bodyText, "Message cannot be empty.");
        Message m = new Message();
        m.setFaceRequest(fr);
        m.setSenderRole("CASTING_COMPANY");
        m.setSenderName(company.getCompanyName());
        m.setBody(text);
        m.setSentAt(LocalDateTime.now());
        m = messageRepo.save(m);

        phVerificationService.notifyProductionHouse(
                fr.getProductionHouse(),
                "Message from " + company.getCompanyName(),
                fr.getProjectName() + ": " + (text.length() > 140 ? text.substring(0, 140) + "..." : text),
                "FACE_REQUEST_MESSAGE",
                fr.getId()
        );
        return toMessageMap(m);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listProductionHouseNotifications(UserAccount user) {
        ProductionHouse ph = phVerificationService.requireForUser(user);
        List<Map<String, Object>> merged = new ArrayList<>();
        for (Notification n : notifRepo.findByProductionHouseIdAndRecipientRoleOrderByCreatedAtDescIdDesc(ph.getId(), "PRODUCTION_HOUSE")) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", n.getId());
            m.put("title", n.getTitle());
            m.put("message", n.getMessage());
            m.put("type", n.getType());
            m.put("referenceId", n.getReferenceId());
            m.put("readFlag", n.isReadFlag());
            m.put("createdAt", n.getCreatedAt() != null ? n.getCreatedAt().toString() : "");
            merged.add(m);
        }
        if (vendorNotifRepo != null && ph.getUserAccount() != null) {
            for (VendorNotification vn : vendorNotifRepo.findByRecipientOrderByCreatedAtDesc(ph.getUserAccount())) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", "VN-" + vn.getId());
                m.put("title", vn.getTitle());
                m.put("message", vn.getMessage());
                m.put("type", vn.getType());
                m.put("referenceId", vn.getReferenceId());
                m.put("readFlag", vn.isReadFlag());
                m.put("createdAt", vn.getCreatedAt() != null ? vn.getCreatedAt().toString() : "");
                merged.add(m);
            }
        }
        merged.sort((a, b) -> String.valueOf(b.get("createdAt")).compareTo(String.valueOf(a.get("createdAt"))));
        return merged;
    }

    @Transactional
    public Map<String, Object> markAllProductionHouseNotificationsRead(UserAccount user) {
        ProductionHouse ph = phVerificationService.requireForUser(user);
        List<Notification> list = notifRepo.findByProductionHouseIdAndRecipientRoleOrderByCreatedAtDescIdDesc(ph.getId(), "PRODUCTION_HOUSE");
        list.forEach(n -> n.setReadFlag(true));
        notifRepo.saveAll(list);
        if (vendorNotifRepo != null && ph.getUserAccount() != null) {
            List<VendorNotification> vlist = vendorNotifRepo.findByRecipientOrderByCreatedAtDesc(ph.getUserAccount());
            vlist.forEach(vn -> vn.setReadFlag(true));
            vendorNotifRepo.saveAll(vlist);
        }
        return Map.of("success", true);
    }

    public Resource loadReferenceFile(String fileName) {
        Path p = REF_FILES_DIR.resolve(Path.of(fileName).getFileName().toString()).normalize();
        if (!p.startsWith(REF_FILES_DIR) || !Files.exists(p)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Reference file not found.");
        }
        try {
            return new UrlResource(p.toUri());
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read reference file.");
        }
    }

    // ==================== MAPPERS ====================

    private Map<String, Object> toSafeCastingCompanyProfile(CastingCompany c, int currentYear) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("companyName", c.getCompanyName());
        m.put("representativeName", c.getRepresentativeName());
        m.put("organizationType", c.getOrganizationType() != null ? c.getOrganizationType() : "Casting Studio");
        m.put("city", c.getCity());
        m.put("state", c.getState());
        m.put("country", c.getCountry());
        m.put("yearEstablished", c.getYearEstablished());
        m.put("experienceYears", c.getYearEstablished() != null ? Math.max(1, currentYear - c.getYearEstablished()) : null);
        m.put("projectTypesInterest", c.getProjectTypesInterest() != null ? c.getProjectTypesInterest() : "Film, Web Series, Ads");
        m.put("talentSought", c.getTalentSought() != null ? c.getTalentSought() : "Actors, Models, Supporting Cast");
        m.put("companyDescription", c.getCompanyDescription());
        m.put("companyLogoPath", c.getCompanyLogoPath());
        m.put("website", c.getWebsite());
        m.put("verifiedBadge", c.isVerifiedBadge());
        return m;
    }

    public Map<String, Object> toFaceRequestSummary(FaceRequest fr) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", fr.getId());
        m.put("requestCode", fr.getRequestCode());
        m.put("projectName", fr.getProjectName());
        m.put("projectType", fr.getProjectType());
        m.put("synopsis", fr.getSynopsis());
        m.put("language", fr.getLanguage());
        m.put("shootLocation", fr.getShootLocation());
        m.put("auditionStartDate", fr.getAuditionStartDate() != null ? fr.getAuditionStartDate().toString() : null);
        m.put("auditionEndDate", fr.getAuditionEndDate() != null ? fr.getAuditionEndDate().toString() : null);
        m.put("shootStartDate", fr.getShootStartDate() != null ? fr.getShootStartDate().toString() : null);
        m.put("shootEndDate", fr.getShootEndDate() != null ? fr.getShootEndDate().toString() : null);
        m.put("status", fr.getStatus());
        m.put("selectedListSubmitted", fr.isSelectedListSubmitted());
        m.put("selectedListSubmittedAt", fr.getSelectedListSubmittedAt() != null ? fr.getSelectedListSubmittedAt().toString() : null);
        m.put("cancellationReason", fr.getCancellationReason());

        Agreement agr = agreementRepo != null ? agreementRepo.findByFaceRequestId(fr.getId()).orElse(null) : null;
        if (agr != null) {
            m.put("agreementStatus", agr.getStatus());
            m.put("agreementPhAccepted", agr.isPhAccepted());
            m.put("agreementCcAccepted", agr.isCcAccepted());
            m.put("agreementPhAcceptedAt", agr.getPhAcceptedAt() != null ? agr.getPhAcceptedAt().toString() : null);
            m.put("agreementCcAcceptedAt", agr.getCcAcceptedAt() != null ? agr.getCcAcceptedAt().toString() : null);
        } else {
            m.put("agreementStatus", "PENDING");
            m.put("agreementPhAccepted", false);
            m.put("agreementCcAccepted", false);
        }

        PaymentRequest activePr = paymentRequestRepo != null
                ? paymentRequestRepo.findFirstByFaceRequestIdOrderByIdDesc(fr.getId()).orElse(null) : null;
        if (activePr != null) {
            m.put("paymentRequestStatus", activePr.getStatus());
            m.put("paymentRequestId", activePr.getId());
            m.put("totalPayableAmount", activePr.getTotalPayableAmount());
            m.put("fundsConfirmed", activePr.isFundsConfirmed());
        }

        String stUpper = upper(fr.getStatus());
        LocalDateTime effectiveViewedAt = fr.getCastingViewedAt();
        if (effectiveViewedAt == null && (!"SENT".equals(stUpper) || (agr != null && agr.isCcAccepted()))) {
            effectiveViewedAt = fr.getCastingRespondedAt() != null ? fr.getCastingRespondedAt() : fr.getUpdatedAt();
        }
        LocalDateTime effectiveRespondedAt = fr.getCastingRespondedAt();
        if (effectiveRespondedAt == null && !"SENT".equals(stUpper)) {
            effectiveRespondedAt = fr.getUpdatedAt();
        }
        m.put("castingViewed", effectiveViewedAt != null);
        m.put("castingViewedAt", effectiveViewedAt != null ? effectiveViewedAt.toString() : null);
        m.put("castingViewedBy", fr.getCastingViewedBy());
        m.put("castingRespondedAt", effectiveRespondedAt != null ? effectiveRespondedAt.toString() : null);

        m.put("rejectionReason", fr.getRejectionReason());
        m.put("notes", fr.getNotes());
        CastingCallPost ccPost = castingCallRepo != null
                ? castingCallRepo.findFirstByFaceRequestIdOrderByIdDesc(fr.getId()).orElse(null) : null;
        m.put("castingCallPostId", ccPost != null ? ccPost.getId() : null);
        m.put("castingCallStatus", ccPost != null ? ccPost.getStatus() : null);
        m.put("castingCallPostCode", ccPost != null ? ccPost.getPostCode() : null);
        m.put("confirmationsCount", confirmationRepo != null
                ? confirmationRepo.findByFaceRequestIdOrderByIdDesc(fr.getId()).size() : 0);
        m.put("bookingOffersCount", bookingOfferRepo != null
                ? bookingOfferRepo.findByFaceRequestIdOrderBySentAtDescIdDesc(fr.getId()).size() : 0);
        in.sp.main.entity.CastingProject linkedProj = castingProjectRepo != null
                ? castingProjectRepo.findBySourceFaceRequestId(fr.getId()).orElse(null) : null;
        m.put("linkedProjectId", linkedProj != null ? linkedProj.getId() : null);
        m.put("linkedProjectStatus", linkedProj != null ? linkedProj.getStatus() : null);
        m.put("linkedWorkflowStatus", linkedProj != null ? linkedProj.getWorkflowStatus() : null);
        m.put("updatedByProductionNotice", linkedProj != null && linkedProj.isUpdatedByProductionNotice());
        m.put("productionHouseId", fr.getProductionHouse().getId());
        m.put("productionHouseName", fr.getProductionHouse().getCompanyName());
        m.put("productionHouseCity", fr.getProductionHouse().getCity());
        m.put("productionHouseVerified", fr.getProductionHouse().isVerifiedBadge());
        m.put("castingCompanyId", fr.getCastingCompany().getId());
        m.put("castingCompanyName", fr.getCastingCompany().getCompanyName());
        m.put("castingCompanyCity", fr.getCastingCompany().getCity());
        m.put("castingCompanyVerified", fr.getCastingCompany().isVerifiedBadge());
        m.put("createdAt", fr.getCreatedAt() != null ? fr.getCreatedAt().toString() : null);
        m.put("updatedAt", fr.getUpdatedAt() != null ? fr.getUpdatedAt().toString() : null);
        m.put("tracking", buildFaceRequestTracking(fr, agr, activePr, effectiveViewedAt, effectiveRespondedAt));
        return m;
    }

    private Map<String, Object> buildFaceRequestTracking(
            FaceRequest fr,
            Agreement agr,
            PaymentRequest pr,
            LocalDateTime viewedAt,
            LocalDateTime respondedAt
    ) {
        String st = upper(fr.getStatus());
        String ccName = fr.getCastingCompany().getCompanyName();
        String phName = fr.getProductionHouse().getCompanyName();

        List<Audition> auditions = auditionRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId());
        long auditionsTotal = auditions.size();
        long auditionsDone = auditions.stream().filter(a -> "COMPLETED".equalsIgnoreCase(a.getStatus())).count();
        List<ShortlistedProfile> shortlists = shortlistRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId());
        long shortlistedCount = shortlists.size();
        long sharedCount = shortlists.stream().filter(ShortlistedProfile::isSharedWithProductionHouse).count();
        long selectedCount = shortlists.stream()
                .filter(sp -> sp.isSharedWithProductionHouse() && "SELECTED".equalsIgnoreCase(sp.getPhDecision()))
                .count();
        List<ActorPayment> actorPays = actorPaymentRepo != null
                ? actorPaymentRepo.findByFaceRequestIdOrderByIdAsc(fr.getId()) : List.of();
        long apTotal = actorPays.size();
        long apPaid = actorPays.stream().filter(ap -> Set.of("PAID", "RECEIVED_BY_ACTOR").contains(upper(ap.getStatus()))).count();
        long apOverdue = actorPays.stream().filter(ap -> "OVERDUE".equalsIgnoreCase(ap.getStatus())).count();

        boolean isRejected = "REJECTED".equals(st);
        boolean isCancelled = "CANCELLED".equals(st);
        boolean isAcceptedOrBeyond = !"SENT".equals(st) && !isRejected && !isCancelled;

        List<Map<String, Object>> steps = new ArrayList<>();
        steps.add(stepMap("SENT", "Request Sent", "DONE",
                "Sent by " + phName + " to " + ccName,
                fr.getCreatedAt()));

        boolean isViewed = viewedAt != null;
        steps.add(stepMap("VIEWED", "Viewed by Casting Studio", isViewed ? "DONE" : "CURRENT",
                isViewed ? ccName + " opened your request" : "Waiting for " + ccName + " to open",
                viewedAt));

        String respState = isRejected ? "REJECTED"
                : (isCancelled && respondedAt == null ? "CANCELLED"
                : (isAcceptedOrBeyond || respondedAt != null ? "DONE" : (isViewed ? "CURRENT" : "PENDING")));
        String respDetail = isRejected
                ? "Declined" + (notBlank(fr.getRejectionReason()) ? ": " + fr.getRejectionReason() : "")
                : (isAcceptedOrBeyond || respondedAt != null ? ccName + " accepted the request"
                : "Awaiting " + ccName + " Accept / Reject");
        steps.add(stepMap("RESPONDED", "Request Decision", respState, respDetail, respondedAt));

        boolean phAgr = agr != null && agr.isPhAccepted();
        boolean ccAgr = agr != null && agr.isCcAccepted();
        boolean bothAgr = phAgr && ccAgr;
        String agrState = (isRejected || isCancelled) && !bothAgr ? (isRejected ? "REJECTED" : "CANCELLED")
                : (bothAgr ? "DONE" : ((phAgr || ccAgr) ? "PARTIAL" : (isAcceptedOrBeyond ? "CURRENT" : "PENDING")));
        String agrDetail = bothAgr ? "Both parties accepted Payment Terms"
                : (ccAgr && !phAgr ? ccName + " accepted Payment Terms — Waiting for Production House"
                : (phAgr && !ccAgr ? phName + " accepted Payment Terms — Waiting for Casting Studio"
                : "Pending Agreement acceptance from both sides"));
        LocalDateTime agrTs = bothAgr
                ? (agr.getPhAcceptedAt() != null && agr.getCcAcceptedAt() != null
                    ? (agr.getPhAcceptedAt().isAfter(agr.getCcAcceptedAt()) ? agr.getPhAcceptedAt() : agr.getCcAcceptedAt())
                    : agr.getUpdatedAt())
                : (ccAgr ? agr.getCcAcceptedAt() : (phAgr ? agr.getPhAcceptedAt() : null));
        steps.add(stepMap("AGREEMENT", "Payment Terms / Agreement", agrState, agrDetail, agrTs));

        String audState = (isRejected || isCancelled) ? (isRejected ? "REJECTED" : "CANCELLED")
                : (sharedCount > 0 || Set.of("PROFILES_SHARED", "CONFIRMATION_SENT", "BOOKING_IN_PROGRESS", "COMPLETED").contains(st) ? "DONE"
                : ((auditionsTotal > 0 || shortlistedCount > 0 || Set.of("CASTING_CALL_LIVE", "AUDITIONS_IN_PROGRESS").contains(st)) ? "PARTIAL"
                : (isAcceptedOrBeyond ? "CURRENT" : "PENDING")));
        String audDetail = auditionsTotal > 0 || shortlistedCount > 0
                ? auditionsTotal + " audition(s) (" + auditionsDone + " rated), " + shortlistedCount + " shortlisted"
                : "Casting Studio searches actors & conducts free auditions";
        steps.add(stepMap("AUDITIONS", "Auditions & Shortlist", audState, audDetail, fr.getAuditionsStartedAt()));

        String selState = (isRejected || isCancelled) ? (isRejected ? "REJECTED" : "CANCELLED")
                : (fr.isSelectedListSubmitted() ? "DONE"
                : (sharedCount > 0 ? "PARTIAL" : "PENDING"));
        String selDetail = fr.isSelectedListSubmitted()
                ? sharedCount + " shared · " + selectedCount + " final selected & locked"
                : (sharedCount > 0 ? sharedCount + " profile(s) shared · " + selectedCount + " selected (Submit Final List)"
                : "Awaiting shared profiles from " + ccName);
        LocalDateTime selTs = fr.getSelectedListSubmittedAt() != null ? fr.getSelectedListSubmittedAt() : fr.getProfilesSharedAt();
        steps.add(stepMap("SELECTION", "Profiles Shared & Final List", selState, selDetail, selTs));

        String prSt = pr != null ? upper(pr.getStatus()) : "";
        String payState = isCancelled && pr == null ? "CANCELLED"
                : ("FUNDS_CONFIRMED".equals(prSt) ? "DONE"
                : (Set.of("PAID", "OFFLINE_PENDING_APPROVAL", "PARTIALLY_REFUNDED").contains(prSt) ? "PARTIAL"
                : ("FAILED".equals(prSt) ? "REJECTED"
                : ("REFUNDED".equals(prSt) ? "CANCELLED"
                : ("SENT".equals(prSt) || "PENDING".equals(prSt) ? "CURRENT" : "PENDING")))));
        String payDetail = pr == null
                ? "Casting Studio sends Payment Request after Final Selected List"
                : switch (prSt) {
                    case "FUNDS_CONFIRMED" -> "Payment confirmed by Casting Studio (₹" + pr.getTotalPayableAmount().toPlainString() + ")";
                    case "PAID" -> "Paid ₹" + pr.getTotalPayableAmount().toPlainString() + " — Awaiting Casting Studio receipt confirm";
                    case "OFFLINE_PENDING_APPROVAL" -> "Offline receipt submitted — Pending Casting Studio approval";
                    case "FAILED" -> "Payment attempt failed — Retry available";
                    case "REFUNDED", "PARTIALLY_REFUNDED" -> "Status: " + prSt;
                    default -> "Payment Request sent (₹" + pr.getTotalPayableAmount().toPlainString() + ") — Awaiting Payment";
                };
        LocalDateTime payTs = pr != null
                ? (pr.getFundsConfirmedAt() != null ? pr.getFundsConfirmedAt()
                : (pr.getPaidAt() != null ? pr.getPaidAt() : pr.getCreatedAt())) : null;
        steps.add(stepMap("PAYMENT", "Escrow Payment", payState, payDetail, payTs));

        String compState = isCancelled ? "CANCELLED"
                : ("COMPLETED".equals(st) || (apTotal > 0 && apPaid == apTotal) ? "DONE"
                : (apTotal > 0 ? "PARTIAL" : "PENDING"));
        String compDetail = isCancelled ? "Cancelled" + (notBlank(fr.getCancellationReason()) ? ": " + fr.getCancellationReason() : "")
                : ("COMPLETED".equals(st) ? "Request completed"
                : (apTotal > 0 ? apPaid + "/" + apTotal + " actor advance(s) paid" + (apOverdue > 0 ? " (" + apOverdue + " OVERDUE)" : "")
                : "Actor advances paid within SLA after receipt confirm"));
        steps.add(stepMap("COMPLETION", "Actor Payouts & Complete", compState, compDetail, fr.getCompletedAt()));

        long doneUnits = steps.stream().mapToLong(s -> switch (String.valueOf(s.get("state"))) {
            case "DONE" -> 2L;
            case "PARTIAL", "CURRENT" -> 1L;
            default -> 0L;
        }).sum();
        int progressPct = (int) Math.min(100, Math.round((doneUnits * 100.0) / (steps.size() * 2.0)));

        String headline = buildTrackingHeadline(st, isViewed, phAgr, ccAgr, prSt, sharedCount, selectedCount, auditionsTotal, apPaid, apTotal, ccName, phName);
        String nextPh = buildNextActionForPh(st, isViewed, phAgr, ccAgr, fr.isSelectedListSubmitted(), prSt, sharedCount, selectedCount, ccName);
        String nextCc = buildNextActionForCc(st, isViewed, phAgr, ccAgr, fr.isSelectedListSubmitted(), prSt, sharedCount, apPaid, apTotal, phName);

        List<Map<String, Object>> timeline = new ArrayList<>();
        if (activityLogRepo != null) {
            activityLogRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId()).stream()
                    .limit(6)
                    .forEach(a -> timeline.add(Map.of(
                            "event", a.getActionType(),
                            "actor", a.getActorName(),
                            "summary", a.getSummary(),
                            "at", a.getCreatedAt() != null ? a.getCreatedAt().toString() : ""
                    )));
        }
        if (timeline.isEmpty()) {
            if (bothAgr || phAgr || ccAgr) {
                timeline.add(Map.of("event", "AGREEMENT", "actor", ccAgr ? ccName : phName, "summary", agrDetail,
                        "at", agrTs != null ? agrTs.toString() : ""));
            }
            if (respondedAt != null) {
                timeline.add(Map.of("event", "DECISION", "actor", ccName, "summary", respDetail, "at", respondedAt.toString()));
            }
            if (viewedAt != null) {
                timeline.add(Map.of("event", "VIEWED", "actor", ccName, "summary", ccName + " viewed request " + fr.getRequestCode(),
                        "at", viewedAt.toString()));
            }
            timeline.add(Map.of("event", "SENT", "actor", phName, "summary", "Request created and sent to " + ccName,
                    "at", fr.getCreatedAt() != null ? fr.getCreatedAt().toString() : ""));
        }

        Map<String, Object> track = new LinkedHashMap<>();
        track.put("progressPercent", progressPct);
        track.put("currentHeadline", headline);
        track.put("nextActionForPh", nextPh);
        track.put("nextActionForCc", nextCc);
        track.put("castingViewed", isViewed);
        track.put("castingViewedAt", viewedAt != null ? viewedAt.toString() : null);
        track.put("castingRespondedAt", respondedAt != null ? respondedAt.toString() : null);
        track.put("agreementPhAccepted", phAgr);
        track.put("agreementCcAccepted", ccAgr);
        track.put("auditionsCount", auditionsTotal);
        track.put("shortlistedCount", shortlistedCount);
        track.put("sharedCount", sharedCount);
        track.put("selectedCount", selectedCount);
        track.put("actorPaymentsPaid", apPaid);
        track.put("actorPaymentsTotal", apTotal);
        track.put("actorPaymentsOverdue", apOverdue);
        track.put("steps", steps);
        track.put("timeline", timeline);
        return track;
    }

    private static Map<String, Object> stepMap(String key, String label, String state, String detail, LocalDateTime ts) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("label", label);
        m.put("state", state);
        m.put("detail", detail);
        m.put("timestamp", ts != null ? ts.toString() : null);
        return m;
    }

    private static String buildTrackingHeadline(
            String st, boolean viewed, boolean phAgr, boolean ccAgr, String prSt,
            long sharedCount, long selectedCount, long audCount, long apPaid, long apTotal,
            String ccName, String phName
    ) {
        if ("CANCELLED".equals(st)) return "Face Request Cancelled";
        if ("REJECTED".equals(st)) return "Declined by " + ccName;
        if ("COMPLETED".equals(st)) return "Completed — Cast & Escrow Settled";
        if ("SENT".equals(st)) {
            return viewed
                    ? "Seen by " + ccName + " — Awaiting Accept/Reject"
                    : "Sent to " + ccName + " — Not opened yet";
        }
        List<String> parts = new ArrayList<>();
        parts.add(ccName + " accepted request");
        if (phAgr && ccAgr) parts.add("Agreement signed by both");
        else if (ccAgr) parts.add(ccName + " accepted Payment Terms (Waiting for " + phName + ")");
        else if (phAgr) parts.add(phName + " accepted Payment Terms (Waiting for " + ccName + ")");
        else parts.add("Payment Terms pending");
        if ("FUNDS_CONFIRMED".equals(prSt)) parts.add("Funds Confirmed (" + apPaid + "/" + apTotal + " actors paid)");
        else if ("PAID".equals(prSt)) parts.add("Paid — Waiting CC confirm");
        else if ("SENT".equals(prSt) || "PENDING".equals(prSt)) parts.add("Payment Requested");
        else if (sharedCount > 0) parts.add(sharedCount + " profile(s) shared, " + selectedCount + " selected");
        else if (audCount > 0) parts.add(audCount + " audition(s) running");
        return String.join(" • ", parts);
    }

    private static String buildNextActionForPh(
            String st, boolean viewed, boolean phAgr, boolean ccAgr, boolean listSubmitted, String prSt,
            long sharedCount, long selectedCount, String ccName
    ) {
        if ("CANCELLED".equals(st) || "REJECTED".equals(st) || "COMPLETED".equals(st)) return "No pending action";
        if ("SENT".equals(st)) return viewed ? ccName + " viewed your request — waiting for Accept/Reject" : "Waiting for " + ccName + " to open your request";
        if (!phAgr) return ccAgr
                ? ccName + " already accepted Payment Terms! Open 'Payments & Agreement' to Accept Agreement"
                : "Open 'Payments & Agreement' to review and Accept Payment Terms";
        if (!ccAgr) return "You accepted Payment Terms — waiting for " + ccName + " to accept";
        if (sharedCount == 0) return "Waiting for " + ccName + " to audition & share actor profiles";
        if (selectedCount == 0) return "Go to Shortlisted Profiles and Select your actors";
        if (!listSubmitted) return "Open 'Payments & Agreement' → click Submit Final Selected List";
        if (prSt.isBlank()) return "Waiting for " + ccName + " to send Payment Request";
        if (Set.of("SENT", "PENDING", "FAILED").contains(prSt)) return "Open 'Payments & Agreement' → click Pay Now";
        if ("PAID".equals(prSt) || "OFFLINE_PENDING_APPROVAL".equals(prSt)) return "Paid — waiting for " + ccName + " to Confirm Receipt";
        return "Payment confirmed — track actor advance payouts in Ledger";
    }

    private static String buildNextActionForCc(
            String st, boolean viewed, boolean phAgr, boolean ccAgr, boolean listSubmitted, String prSt,
            long sharedCount, long apPaid, long apTotal, String phName
    ) {
        if ("CANCELLED".equals(st) || "REJECTED".equals(st) || "COMPLETED".equals(st)) return "No pending action";
        if ("SENT".equals(st)) return "Review characters & click Accept or Reject Request";
        if (!ccAgr) return "Review Agreement & click Accept Agreement";
        if (sharedCount == 0) return "Search actors below, conduct auditions & Share Selected Profiles";
        if (!phAgr) return "Waiting for " + phName + " to accept Payment Terms";
        if (!listSubmitted) return "Waiting for " + phName + " to submit Final Selected List";
        if (prSt.isBlank()) return "Click Calculate & Send Payment Request";
        if (Set.of("SENT", "PENDING", "FAILED").contains(prSt)) return "Waiting for " + phName + " to pay Payment Request";
        if ("PAID".equals(prSt) || "OFFLINE_PENDING_APPROVAL".equals(prSt)) return "Click Confirm Funds Received";
        if (apTotal > 0 && apPaid < apTotal) return "Pay remaining actor advances (" + apPaid + "/" + apTotal + " paid)";
        return "All actor advances paid — Mark Request Completed when done";
    }

    public Map<String, Object> toFaceRequestDetail(FaceRequest fr, boolean productionHouseView) {
        Map<String, Object> m = toFaceRequestSummary(fr);
        List<Map<String, Object>> refsMeta = parseRefFilesMeta(fr.getReferenceFilesJson());
        m.put("referenceFilesMeta", refsMeta);
        m.put("referenceFiles", refsMeta.stream().map(r -> String.valueOf(r.get("url"))).toList());
        List<CastingCharacter> chars = charRepo.findByFaceRequestIdOrderByIdAsc(fr.getId());
        m.put("characters", chars.stream().map(ch -> {
            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("id", ch.getId());
            cm.put("name", ch.getName());
            cm.put("roleDescription", ch.getRoleDescription());
            cm.put("gender", ch.getGender());
            cm.put("ageMin", ch.getAgeMin());
            cm.put("ageMax", ch.getAgeMax());
            cm.put("language", ch.getLanguage());
            cm.put("lookOrSkills", ch.getLookOrSkills());
            cm.put("actorsNeeded", ch.getActorsNeeded());
            cm.put("budgetPerActor", ch.getBudgetPerActor());
            cm.put("budgetNote", ch.getBudgetNote());
            return cm;
        }).toList());

        List<ShortlistedProfile> profiles = productionHouseView
                ? shortlistRepo.findByFaceRequestIdAndSharedWithProductionHouseTrueOrderBySharedAtDescIdDesc(fr.getId())
                : shortlistRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId());
        m.put("shortlistedProfiles", profiles.stream().map(sp -> toShortlistedProfileMap(sp, productionHouseView)).toList());
        m.put("sharedProfilesCount", (int) profiles.stream().filter(ShortlistedProfile::isSharedWithProductionHouse).count());

        if (castingCallRepo != null) {
            castingCallRepo.findFirstByFaceRequestIdOrderByIdDesc(fr.getId()).ifPresent(ccPost -> {
                Map<String, Object> cp = new LinkedHashMap<>();
                cp.put("id", ccPost.getId());
                cp.put("postCode", ccPost.getPostCode());
                cp.put("title", ccPost.getTitle());
                cp.put("status", ccPost.getStatus());
                cp.put("auditionLocation", ccPost.getAuditionLocation());
                cp.put("publishedAt", ccPost.getPublishedAt() != null ? ccPost.getPublishedAt().toString() : null);
                cp.put("applicationsCount", applicationRepo != null ? applicationRepo.findByCastingCallPostIdOrderByAppliedAtDescIdDesc(ccPost.getId()).size() : 0);
                m.put("castingCallPost", cp);
            });
        }

        if (confirmationRepo != null) {
            m.put("confirmations", confirmationRepo.findByFaceRequestIdOrderByIdDesc(fr.getId()).stream().map(c -> {
                Map<String, Object> cm = new LinkedHashMap<>();
                cm.put("id", c.getId());
                cm.put("shortlistedProfileId", c.getShortlistedProfile().getId());
                cm.put("characterId", c.getCharacter().getId());
                cm.put("characterName", c.getCharacter().getName());
                cm.put("artistId", c.getArtist().getId());
                cm.put("actorName", c.getArtist().getFullName());
                cm.put("confirmedAdvanceAmount", c.getConfirmedAdvanceAmount());
                cm.put("status", c.getStatus());
                cm.put("sentToCastingAt", c.getSentToCastingAt() != null ? c.getSentToCastingAt().toString() : null);
                return cm;
            }).toList());
        }

        if (bookingOfferRepo != null) {
            m.put("bookingOffers", bookingOfferRepo.findByFaceRequestIdOrderBySentAtDescIdDesc(fr.getId()).stream().map(o -> {
                Map<String, Object> om = new LinkedHashMap<>();
                om.put("id", o.getId());
                om.put("shortlistedProfileId", o.getShortlistedProfile().getId());
                om.put("characterId", o.getCharacter().getId());
                om.put("characterName", o.getCharacter().getName());
                om.put("artistId", o.getArtist().getId());
                om.put("actorName", o.getArtist().getFullName());
                om.put("roleName", o.getRoleName());
                om.put("shootStartDate", o.getShootStartDate() != null ? o.getShootStartDate().toString() : null);
                om.put("shootEndDate", o.getShootEndDate() != null ? o.getShootEndDate().toString() : null);
                om.put("totalFeeAmount", o.getTotalFeeAmount());
                om.put("advanceAmount", o.getAdvanceAmount());
                om.put("status", o.getStatus());
                om.put("sentAt", o.getSentAt() != null ? o.getSentAt().toString() : null);
                om.put("respondedAt", o.getRespondedAt() != null ? o.getRespondedAt().toString() : null);
                return om;
            }).toList());
        }

        if (!productionHouseView) {
            m.put("aboutCompany", buildAboutCompanyMap(fr.getProductionHouse()));
            m.put("aboutProject", buildAboutProjectMap(fr, chars, refsMeta));
            m.put("auditions", auditionRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId()).stream()
                    .map(this::toAuditionMap).toList());
            if (inviteRepo != null) {
                m.put("invites", inviteRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId()).stream().map(inv -> {
                    Map<String, Object> im = new LinkedHashMap<>();
                    im.put("id", inv.getId());
                    im.put("characterId", inv.getCharacter().getId());
                    im.put("characterName", inv.getCharacter().getName());
                    im.put("artistId", inv.getArtist().getId());
                    im.put("artistName", inv.getArtist().getFullName());
                    im.put("auditionMode", inv.getAuditionMode());
                    im.put("scheduledDate", inv.getScheduledDate() != null ? inv.getScheduledDate().toString() : null);
                    im.put("scheduledTime", inv.getScheduledTime());
                    im.put("status", inv.getStatus());
                    im.put("declineReason", inv.getDeclineReason());
                    im.put("selfTapeVideoUrl", inv.getSelfTapeVideoUrl());
                    return im;
                }).toList());
            }
            if (applicationRepo != null) {
                m.put("applications", applicationRepo.findByFaceRequestIdOrderByAppliedAtDescIdDesc(fr.getId()).stream().map(ap -> {
                    Map<String, Object> am = new LinkedHashMap<>();
                    am.put("id", ap.getId());
                    am.put("characterId", ap.getCharacter() != null ? ap.getCharacter().getId() : null);
                    am.put("characterName", ap.getCharacter() != null ? ap.getCharacter().getName() : "Open Role");
                    am.put("artistId", ap.getArtist().getId());
                    am.put("artistName", ap.getArtist().getFullName());
                    am.put("artistCity", ap.getArtist().getCity());
                    am.put("artistAge", ap.getArtist().getAge());
                    am.put("artistGender", ap.getArtist().getGender());
                    am.put("photoUrl", notBlank(ap.getPhotoUrlSnapshot()) ? ap.getPhotoUrlSnapshot() : ap.getArtist().getAvatarUrl());
                    am.put("showreelUrl", notBlank(ap.getShowreelUrlSnapshot()) ? ap.getShowreelUrlSnapshot() : ap.getArtist().getVideoUrl());
                    am.put("coverMessage", ap.getCoverMessage());
                    am.put("status", ap.getStatus());
                    am.put("appliedAt", ap.getAppliedAt() != null ? ap.getAppliedAt().toString() : null);
                    return am;
                }).toList());
            }
        }
        return m;
    }

    private Map<String, Object> buildAboutCompanyMap(ProductionHouse ph) {
        Map<String, Object> c = new LinkedHashMap<>();
        int currentYear = LocalDate.now().getYear();
        c.put("id", ph.getId());
        c.put("companyName", ph.getCompanyName());
        c.put("companyType", ph.getCompanyType());
        c.put("yearEstablished", ph.getYearEstablished());
        c.put("experienceYears", ph.getYearEstablished() != null ? Math.max(1, currentYear - ph.getYearEstablished()) : null);
        c.put("registeredOfficeAddress", ph.getRegisteredOfficeAddress());
        c.put("city", ph.getCity());
        c.put("state", ph.getState());
        c.put("officialEmail", ph.getOfficialEmail());
        c.put("phoneNumber", ph.getPhoneNumber());
        c.put("whatsappNumber", ph.getWhatsappNumber());
        c.put("websiteUrl", ph.getWebsiteUrl());
        c.put("instagramUrl", ph.getInstagramUrl());
        c.put("youtubeUrl", ph.getYoutubeUrl());
        c.put("linkedinUrl", ph.getLinkedinUrl());
        c.put("description", ph.getDescription());
        c.put("logoUrl", ph.getLogoUrl());
        c.put("contactPersonName", ph.getContactPersonName());
        c.put("contactPersonDesignation", ph.getContactPersonDesignation());
        c.put("contactPersonMobile", ph.getContactPersonMobile());
        c.put("contactPersonEmail", ph.getContactPersonEmail());
        c.put("verifiedBadge", ph.isVerifiedBadge());
        c.put("verificationStatus", ph.getVerificationStatus());
        c.put("newcomerWithoutPastProjects", ph.isNewcomerWithoutPastProjects());
        c.put("sampleWorkNote", ph.getSampleWorkNote());
        c.put("sampleWorkLinks", ph.getSampleWorkLinks());
        if (projectProofRepo != null) {
            c.put("pastProjects", projectProofRepo.findByProductionHouseIdOrderByIdAsc(ph.getId()).stream().map(pp -> {
                Map<String, Object> pm = new LinkedHashMap<>();
                pm.put("projectName", pp.getProjectName());
                pm.put("projectType", pp.getProjectType());
                pm.put("releaseYear", pp.getReleaseYear());
                pm.put("roleDescription", pp.getRoleDescription());
                pm.put("projectLink", pp.getProjectLink());
                pm.put("posterOrImdbLink", pp.getPosterOrImdbLink());
                return pm;
            }).toList());
        } else {
            c.put("pastProjects", List.of());
        }
        return c;
    }

    private Map<String, Object> buildAboutProjectMap(
            FaceRequest fr, List<CastingCharacter> chars, List<Map<String, Object>> refsMeta
    ) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("projectName", fr.getProjectName());
        p.put("projectType", fr.getProjectType());
        p.put("synopsis", fr.getSynopsis());
        p.put("language", fr.getLanguage());
        p.put("shootLocation", fr.getShootLocation());
        p.put("auditionStartDate", fr.getAuditionStartDate() != null ? fr.getAuditionStartDate().toString() : null);
        p.put("auditionEndDate", fr.getAuditionEndDate() != null ? fr.getAuditionEndDate().toString() : null);
        p.put("shootStartDate", fr.getShootStartDate() != null ? fr.getShootStartDate().toString() : null);
        p.put("shootEndDate", fr.getShootEndDate() != null ? fr.getShootEndDate().toString() : null);
        p.put("notes", fr.getNotes());
        p.put("referenceFilesMeta", refsMeta);
        int totalFaces = chars.stream().mapToInt(CastingCharacter::getActorsNeeded).sum();
        p.put("totalFacesNeeded", totalFaces);
        p.put("totalCharacters", chars.size());

        ProductionProject linked = null;
        if (prodProjectRepo != null) {
            linked = prodProjectRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(fr.getProductionHouse().getId())
                    .stream()
                    .filter(pp -> pp.getProjectTitle() != null && pp.getProjectTitle().trim().equalsIgnoreCase(fr.getProjectName().trim()))
                    .findFirst().orElse(null);
        }
        if (linked != null) {
            p.put("genre", linked.getGenre());
            p.put("directorName", linked.getDirectorName());
            p.put("producerName", linked.getProducerName());
            p.put("productionStage", linked.getProductionStage());
            p.put("logline", linked.getLogline());
            p.put("projectDetails", linked.getProjectDetails());
            p.put("posterUrl", linked.getPosterUrl());
            p.put("trailerUrl", linked.getTrailerUrl());
            p.put("totalEstimatedBudget", linked.getTotalEstimatedBudget());
            p.put("expectedTimeline", linked.getExpectedTimeline());
            if (!notBlank(fr.getSynopsis()) && notBlank(linked.getLogline())) {
                p.put("synopsis", linked.getLogline());
            }
            if (!notBlank(fr.getLanguage()) && notBlank(linked.getProjectLanguage())) {
                p.put("language", linked.getProjectLanguage());
            }
        }
        return p;
    }

    private Map<String, Object> toCastingActorMap(ArtistProfile a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("fullName", a.getFullName());
        m.put("category", a.getCategory());
        m.put("gender", a.getGender());
        m.put("age", a.getAge());
        m.put("city", a.getCity());
        m.put("languages", a.getLanguages());
        m.put("skills", a.getSkills());
        m.put("bio", a.getBio());
        m.put("avatarUrl", a.getAvatarUrl());
        m.put("videoUrl", a.getVideoUrl());
        m.put("portfolioUrl", a.getPortfolioUrl());
        m.put("expertise", a.getExpertise());
        m.put("profileVerified", a.isProfileVerified());
        return m;
    }

    private Map<String, Object> toAuditionMap(Audition au) {
        ArtistProfile a = au.getArtist();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", au.getId());
        m.put("faceRequestId", au.getFaceRequest().getId());
        m.put("characterId", au.getCharacter().getId());
        m.put("characterName", au.getCharacter().getName());
        m.put("artistId", a.getId());
        m.put("artistName", a.getFullName());
        m.put("artistAvatar", a.getAvatarUrl());
        m.put("artistCity", a.getCity());
        m.put("auditionMode", au.getAuditionMode());
        m.put("scheduledDate", au.getScheduledDate() != null ? au.getScheduledDate().toString() : null);
        m.put("scheduledTime", au.getScheduledTime());
        m.put("locationOrInstructions", au.getLocationOrInstructions());
        m.put("selfTapeVideoUrl", au.getSelfTapeVideoUrl());
        m.put("status", au.getStatus());
        m.put("rating", au.getRating());
        m.put("notes", au.getNotes());
        m.put("createdAt", au.getCreatedAt() != null ? au.getCreatedAt().toString() : null);
        return m;
    }

    private Map<String, Object> toShortlistedProfileMap(ShortlistedProfile sp, boolean redactDirectContact) {
        ArtistProfile a = sp.getArtist();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", sp.getId());
        m.put("faceRequestId", sp.getFaceRequest().getId());
        m.put("requestCode", sp.getFaceRequest().getRequestCode());
        m.put("projectName", sp.getFaceRequest().getProjectName());
        m.put("castingCompanyName", sp.getFaceRequest().getCastingCompany().getCompanyName());
        m.put("characterId", sp.getCharacter().getId());
        m.put("characterName", sp.getCharacter().getName());
        m.put("artistId", a.getId());
        m.put("actorName", a.getFullName());
        m.put("avatarUrl", a.getAvatarUrl());
        m.put("age", a.getAge());
        m.put("gender", a.getGender());
        m.put("city", a.getCity());
        m.put("languages", a.getLanguages());
        m.put("skills", a.getSkills());
        m.put("showreelUrl", notBlank(a.getPortfolioUrl()) ? a.getPortfolioUrl() : a.getVideoUrl());
        m.put("auditionVideoUrl", notBlank(sp.getAuditionVideoUrl()) ? sp.getAuditionVideoUrl() : a.getVideoUrl());
        m.put("castingNotes", sp.getCastingNotes());
        m.put("sharedWithProductionHouse", sp.isSharedWithProductionHouse());
        m.put("phDecision", sp.getPhDecision());
        m.put("phNotes", sp.getPhNotes());
        m.put("agreedAdvanceAmount", sp.getAgreedAdvanceAmount() != null ? sp.getAgreedAdvanceAmount() : sp.getCharacter().getBudgetPerActor());
        m.put("totalFeeAmount", sp.getTotalFeeAmount() != null ? sp.getTotalFeeAmount() : sp.getCharacter().getBudgetPerActor());
        m.put("confirmationSent", sp.isConfirmationSent());
        m.put("bookingStatus", sp.getBookingStatus());
        m.put("consentStatus", sp.getConsentStatus());
        m.put("contactReleased", sp.isContactReleased());
        m.put("contactReleasedAt", sp.getContactReleasedAt() != null ? sp.getContactReleasedAt().toString() : null);
        m.put("contactReleasePaymentId", sp.getContactReleasePaymentId());
        m.put("contactAvailableMessage", sp.isContactReleased()
                ? "Contact released"
                : "Contact available after actor consent and payment");
        m.put("sharedAt", sp.getSharedAt() != null ? sp.getSharedAt().toString() : null);
        m.put("decidedAt", sp.getDecidedAt() != null ? sp.getDecidedAt().toString() : null);
        // Never expose direct actor phone/email/address to Production House before consent + verified payment
        if (!redactDirectContact || sp.isContactReleased()) {
            m.put("artistCity", a.getCity());
        }
        if (sp.isContactReleased()) {
            m.put("phone", a.getPhone());
            m.put("email", a.getEmail());
            m.put("releasedPhone", a.getPhone());
            m.put("releasedEmail", a.getEmail());
        }
        UserAccount ua = (userAccountRepo != null && notBlank(a.getEmail()))
                ? userAccountRepo.findFirstByEmailIgnoreCase(a.getEmail().trim()).orElse(null)
                : null;
        m.put("artistProfile", buildArtistProfilePortfolioMap(a, ua, sp.getAudition()));
        m.put("artistPosts", buildArtistPostsList(a, ua));
        m.put("previousWorks", buildPreviousWorksList(a, ua, sp.getFaceRequest() != null ? sp.getFaceRequest().getId() : null));
        return m;
    }

    /** Builds a strictly non-contact artist portfolio snapshot (never includes phone or email). */
    private Map<String, Object> buildArtistProfilePortfolioMap(ArtistProfile a, UserAccount ua, Audition audition) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("artistId", a.getId());
        p.put("fullName", a.getFullName());
        p.put("avatarUrl", a.getAvatarUrl());
        p.put("category", notBlank(a.getCategory()) ? a.getCategory() : (ua != null ? ua.getProfessionalCategory() : null));
        p.put("secondaryRoles", a.getSecondaryRoles());
        p.put("expertise", a.getExpertise());
        p.put("experienceCategory", ua != null ? ua.getExperienceCategory() : null);
        p.put("agencyName", a.getAgencyName());
        p.put("gender", a.getGender());
        p.put("age", a.getAge());
        p.put("city", a.getCity());
        p.put("languages", a.getLanguages());
        p.put("skills", a.getSkills());
        p.put("bio", notBlank(a.getBio()) ? a.getBio() : (ua != null ? ua.getPortfolioOrBio() : null));
        p.put("availabilityLabel", ua != null ? ua.getAvailabilityLabel() : null);
        p.put("profileVerified", a.isProfileVerified());
        p.put("verificationStatus", notBlank(a.getVerificationStatus())
                ? a.getVerificationStatus()
                : (ua != null && ua.getVerificationStatus() != null ? ua.getVerificationStatus().name() : null));
        p.put("showcaseBadge", a.isShowcaseBadge());
        p.put("platinumTier", a.isPlatinumTier());
        p.put("featuredTier", a.isFeaturedTier());
        p.put("risingStar", a.isRisingStar());
        p.put("height", a.getHeight());
        p.put("weight", a.getWeight());
        p.put("eyeColor", a.getEyeColor());
        p.put("hairColor", a.getHairColor());
        p.put("complexion", a.getComplexion());
        p.put("keywords", a.getKeywords());
        p.put("portfolioUrl", a.getPortfolioUrl());
        p.put("videoTitle", a.getVideoTitle());
        p.put("videoUrl", a.getVideoUrl());
        p.put("viewsCount", a.getViewsCount());
        if (audition != null) {
            p.put("auditionRating", audition.getRating());
            p.put("auditionMode", audition.getAuditionMode());
            p.put("auditionNotes", audition.getNotes());
            p.put("auditionStatus", audition.getStatus());
        }
        return p;
    }

    /** Collects artist video posts / reels while filtering internal company promos. */
    private List<Map<String, Object>> buildArtistPostsList(ArtistProfile a, UserAccount ua) {
        List<Map<String, Object>> posts = new ArrayList<>();
        if (professionalVideoRepo != null && ua != null) {
            for (ProfessionalVideo v : professionalVideoRepo.findByUserOrderByUploadedAtDescIdDesc(ua)) {
                if ("COMPANY_PROMO".equalsIgnoreCase(v.getVideoType())) {
                    continue;
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", v.getId());
                item.put("title", v.getTitle());
                item.put("category", v.getCategory());
                item.put("videoUrl", v.getVideoUrl());
                item.put("durationLabel", v.getDurationLabel());
                item.put("videoType", v.getVideoType() != null ? v.getVideoType() : "PORTFOLIO");
                item.put("description", v.getDescription());
                item.put("uploadedAt", v.getUploadedAt() != null ? v.getUploadedAt().toLocalDate().toString() : null);
                posts.add(item);
            }
        }
        if (posts.isEmpty() && notBlank(a.getVideoUrl())) {
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("id", null);
            fallback.put("title", notBlank(a.getVideoTitle()) ? a.getVideoTitle() : (a.getFullName() + " Showreel"));
            fallback.put("category", a.getCategory());
            fallback.put("videoUrl", a.getVideoUrl());
            fallback.put("durationLabel", null);
            fallback.put("videoType", "SHOWREEL");
            fallback.put("description", a.getExpertise());
            fallback.put("uploadedAt", null);
            posts.add(fallback);
        }
        return posts;
    }

    /** Collects non-confidential past casting, Face Request booking, and event credits. */
    private List<Map<String, Object>> buildPreviousWorksList(ArtistProfile a, UserAccount ua, Long currentFaceRequestId) {
        List<Map<String, Object>> works = new ArrayList<>();
        Set<String> dedupe = new HashSet<>();

        if (projectApplicationRepo != null) {
            Set<String> notableStatuses = Set.of(
                    "SELECTED", "CONFIRMED", "OFFER_ACCEPTED", "CONTRACT_SIGNED", "AUDITION_COMPLETED", "SHORTLISTED"
            );
            Map<Long, in.sp.main.entity.CastingProject> projectCache = new HashMap<>();
            for (in.sp.main.entity.ProjectApplication pa : projectApplicationRepo.findByArtistIdOrderByAppliedAtDesc(a.getId())) {
                String status = pa.getStatus() != null ? pa.getStatus().toUpperCase(Locale.ROOT) : "";
                if (!notableStatuses.contains(status)) {
                    continue;
                }
                in.sp.main.entity.CastingProject proj = projectCache.computeIfAbsent(
                        pa.getProjectId(),
                        pid -> castingProjectRepo != null ? castingProjectRepo.findById(pid).orElse(null) : null
                );
                if (proj != null && currentFaceRequestId != null && currentFaceRequestId.equals(proj.getSourceFaceRequestId())) {
                    continue;
                }
                String title = proj != null ? proj.getProjectTitle() : ("Casting Project #" + pa.getProjectId());
                String role = notBlank(pa.getAssignedRole()) ? pa.getAssignedRole() : pa.getRoleName();
                String key = ("CP|" + title + "|" + role).toLowerCase(Locale.ROOT);
                if (!dedupe.add(key)) continue;

                Map<String, Object> w = new LinkedHashMap<>();
                w.put("source", "CASTING_PROJECT");
                w.put("title", title);
                w.put("projectType", proj != null ? proj.getProjectType() : "Project");
                w.put("roleName", role);
                w.put("productionHouseName", proj != null ? proj.getProductionHouseName() : null);
                w.put("studioName", proj != null ? proj.getCastingCompanyName() : null);
                w.put("status", status);
                w.put("date", proj != null && proj.getPostedDate() != null
                        ? proj.getPostedDate().toString()
                        : (pa.getAppliedAt() != null ? pa.getAppliedAt().toLocalDate().toString() : null));
                works.add(w);
            }
        }

        if (bookingOfferRepo != null) {
            Set<String> bookedStatuses = Set.of("CONFIRMED", "ADVANCE_PAID", "ACCEPTED");
            for (BookingOffer bo : bookingOfferRepo.findByArtistIdInOrderBySentAtDescIdDesc(List.of(a.getId()))) {
                String status = bo.getStatus() != null ? bo.getStatus().toUpperCase(Locale.ROOT) : "";
                if (!bookedStatuses.contains(status)) continue;
                FaceRequest fr = bo.getFaceRequest();
                if (fr != null && currentFaceRequestId != null && currentFaceRequestId.equals(fr.getId())) continue;
                String title = fr != null ? fr.getProjectName() : "Production Booking";
                String role = bo.getRoleName();
                String key = ("FR|" + title + "|" + role).toLowerCase(Locale.ROOT);
                if (!dedupe.add(key)) continue;

                Map<String, Object> w = new LinkedHashMap<>();
                w.put("source", "FACE_REQUEST_BOOKING");
                w.put("title", title);
                w.put("projectType", fr != null ? fr.getProjectType() : "Film/Project");
                w.put("roleName", role);
                w.put("productionHouseName", fr != null && fr.getProductionHouse() != null ? fr.getProductionHouse().getCompanyName() : null);
                w.put("studioName", bo.getCastingCompany() != null ? bo.getCastingCompany().getCompanyName() : null);
                w.put("status", status);
                w.put("date", bo.getShootStartDate() != null ? bo.getShootStartDate().toString()
                        : (bo.getSentAt() != null ? bo.getSentAt().toLocalDate().toString() : null));
                works.add(w);
            }
        }

        if (eventBookingRepo != null && ua != null) {
            Set<String> eventStatuses = Set.of("CONFIRMED", "COMPLETED");
            for (EventProfessionalBooking eb : eventBookingRepo.findByProfessionalOrderByIdDesc(ua)) {
                String status = eb.getStatus() != null ? eb.getStatus().toUpperCase(Locale.ROOT) : "";
                if (!eventStatuses.contains(status)) continue;
                Event ev = eb.getEvent();
                String title = ev != null ? ev.getEventName() : "Live Event";
                String role = eb.getRequiredCategory();
                String key = ("EV|" + title + "|" + role).toLowerCase(Locale.ROOT);
                if (!dedupe.add(key)) continue;

                Map<String, Object> w = new LinkedHashMap<>();
                w.put("source", "EVENT_BOOKING");
                w.put("title", title);
                w.put("projectType", ev != null ? ev.getEventType() : "Event");
                w.put("roleName", role);
                w.put("productionHouseName", null);
                w.put("studioName", eb.getEventLocation());
                w.put("status", status);
                w.put("date", eb.getEventDate() != null ? eb.getEventDate().toString() : null);
                works.add(w);
            }
        }
        return works;
    }

    private Map<String, Object> toMessageMap(Message msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", msg.getId());
        m.put("faceRequestId", msg.getFaceRequest().getId());
        m.put("senderRole", msg.getSenderRole());
        m.put("senderName", msg.getSenderName());
        m.put("body", msg.getBody());
        m.put("sentAt", msg.getSentAt() != null ? msg.getSentAt().toString() : "");
        return m;
    }

    // ==================== PARSING & STORAGE HELPERS ====================

    private List<Map<String, Object>> storeReferenceFilesMeta(
            List<MultipartFile> files, String defaultVisibility, List<String> perFileVisibility
    ) {
        if (files == null || files.isEmpty()) return List.of();
        List<Map<String, Object>> items = new ArrayList<>();
        try {
            Files.createDirectories(REF_FILES_DIR);
            int idx = 0;
            for (MultipartFile f : files) {
                if (f == null || f.isEmpty()) { idx++; continue; }
                String orig = f.getOriginalFilename() == null ? "ref" : Path.of(f.getOriginalFilename()).getFileName().toString();
                String safe = UUID.randomUUID() + "_" + orig.replaceAll("[^a-zA-Z0-9._-]", "_");
                Files.copy(f.getInputStream(), REF_FILES_DIR.resolve(safe).normalize(), StandardCopyOption.REPLACE_EXISTING);
                String vis = (perFileVisibility != null && idx < perFileVisibility.size() && notBlank(perFileVisibility.get(idx)))
                        ? upper(perFileVisibility.get(idx)) : defaultVisibility;
                if (!"PUBLIC".equals(vis)) vis = "PRIVATE_SELECTED_ONLY";
                Map<String, Object> meta = new LinkedHashMap<>();
                meta.put("url", "/api/face-requests/files/" + safe);
                meta.put("name", orig);
                meta.put("visibility", vis);
                items.add(meta);
                idx++;
            }
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save reference files.");
        }
        return items;
    }

    private List<Map<String, Object>> parseRefFilesMeta(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            List<Object> raw = JSON.readValue(json, new TypeReference<>() {});
            List<Map<String, Object>> out = new ArrayList<>();
            int idx = 1;
            for (Object item : raw) {
                if (item instanceof Map<?, ?> rawMap) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("url", rawMap.get("url") != null ? String.valueOf(rawMap.get("url")) : "");
                    m.put("name", rawMap.get("name") != null ? String.valueOf(rawMap.get("name")) : "Reference #" + idx);
                    m.put("visibility", rawMap.get("visibility") != null ? String.valueOf(rawMap.get("visibility")) : "PRIVATE_SELECTED_ONLY");
                    out.add(m);
                } else if (item != null) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("url", String.valueOf(item));
                    m.put("name", "Reference #" + idx);
                    m.put("visibility", "PRIVATE_SELECTED_ONLY");
                    out.add(m);
                }
                idx++;
            }
            return out;
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private List<String> storeReferenceFiles(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) return List.of();
        List<String> urls = new ArrayList<>();
        try {
            Files.createDirectories(REF_FILES_DIR);
            for (MultipartFile f : files) {
                if (f == null || f.isEmpty()) continue;
                String orig = f.getOriginalFilename() == null ? "ref" : Path.of(f.getOriginalFilename()).getFileName().toString();
                String safe = UUID.randomUUID() + "_" + orig.replaceAll("[^a-zA-Z0-9._-]", "_");
                Files.copy(f.getInputStream(), REF_FILES_DIR.resolve(safe).normalize(), StandardCopyOption.REPLACE_EXISTING);
                urls.add("/api/face-requests/files/" + safe);
            }
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save reference files.");
        }
        return urls;
    }

    private List<Long> parseLongList(Object raw) {
        List<Long> out = new ArrayList<>();
        if (raw instanceof Collection<?> col) {
            for (Object o : col) {
                Long v = parseLongOrNull(o);
                if (v != null) out.add(v);
            }
        } else if (raw instanceof String s && !s.isBlank()) {
            String trimmed = s.trim();
            if (trimmed.startsWith("[")) {
                try {
                    List<Object> arr = JSON.readValue(trimmed, new TypeReference<>() {});
                    for (Object o : arr) {
                        Long v = parseLongOrNull(o);
                        if (v != null) out.add(v);
                    }
                    return out;
                } catch (Exception ignored) {}
            }
            for (String tok : trimmed.split(",")) {
                Long v = parseLongOrNull(tok);
                if (v != null) out.add(v);
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseCharList(Object raw) {
        if (raw instanceof List<?> list) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object o : list) {
                if (o instanceof Map<?, ?> m) out.add((Map<String, Object>) m);
            }
            return out;
        }
        if (raw instanceof String s && !s.isBlank()) {
            try {
                return JSON.readValue(s, LIST_MAP_TYPE);
            } catch (Exception ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid character list JSON.");
            }
        }
        return List.of();
    }

    private List<String> parseStrList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return JSON.readValue(json, LIST_STR_TYPE);
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private String toJsonSafe(Object obj) {
        try { return JSON.writeValueAsString(obj); } catch (Exception e) { return "[]"; }
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static String reqStr(String v, String err) {
        if (v == null || v.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, err);
        return v.trim();
    }
    private static String trimOrNull(String v) { return v == null || v.isBlank() ? null : v.trim(); }
    private static boolean notBlank(String v) { return v != null && !v.isBlank(); }
    private static String safeLower(String v) { return v == null ? "" : v.trim().toLowerCase(Locale.ROOT); }
    private static String upper(String v) { return v == null ? "" : v.trim().toUpperCase(Locale.ROOT); }
    private static Integer parseIntOrNull(String v) {
        if (v == null || v.isBlank()) return null;
        try { return Integer.parseInt(v.trim()); } catch (NumberFormatException e) { return null; }
    }
    private static Long parseLongOrNull(Object o) {
        if (o == null) return null;
        try { return Long.parseLong(String.valueOf(o).trim()); } catch (NumberFormatException e) { return null; }
    }
    private static BigDecimal parseBigDecimalOrNull(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return new BigDecimal(String.valueOf(o).trim()); } catch (NumberFormatException e) { return null; }
    }
    private static LocalDate parseDateOrNull(String v) {
        if (v == null || v.isBlank()) return null;
        try { return LocalDate.parse(v.trim()); } catch (Exception e) { return null; }
    }
}
