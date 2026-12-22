package com.example.demo.service;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorNotification;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.PlatformContractRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import in.sp.main.entity.ActingRequirement;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.AuditionSchedule;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.entity.ProjectApplication;
import in.sp.main.repository.ActingRequirementRepository;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.AuditionScheduleRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.repository.ProjectApplicationRepository;
import in.sp.main.service.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CastingPortalBridgeService {

    private final CastingCompanyRepository companyRepo;
    private final CastingProjectRepository projectRepo;
    private final ArtistProfileRepository artistRepo;
    private final ProjectApplicationRepository applicationRepo;
    private final AuditionScheduleRepository auditionRepo;
    private final UserAccountRepository userAccountRepo;
    private final VendorNotificationRepository notificationRepo;
    private final NotificationService companyNotificationService;
    private final PlatformContractService contractService;
    private final PlatformContractRepository contractRepo;
    private final AuditLogService auditLogService;
    private final InvestorWorkspaceService investorWorkspaceService;
    private final ActingRequirementRepository actingReqRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PlatformPaymentService paymentService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.PlatformPaymentRecordRepository paymentRecordRepo;

    public CastingPortalBridgeService(
            CastingCompanyRepository companyRepo,
            CastingProjectRepository projectRepo,
            ArtistProfileRepository artistRepo,
            ProjectApplicationRepository applicationRepo,
            AuditionScheduleRepository auditionRepo,
            UserAccountRepository userAccountRepo,
            VendorNotificationRepository notificationRepo,
            NotificationService companyNotificationService,
            PlatformContractService contractService,
            PlatformContractRepository contractRepo,
            AuditLogService auditLogService,
            InvestorWorkspaceService investorWorkspaceService,
            ActingRequirementRepository actingReqRepo
    ) {
        this.companyRepo = companyRepo;
        this.projectRepo = projectRepo;
        this.artistRepo = artistRepo;
        this.applicationRepo = applicationRepo;
        this.auditionRepo = auditionRepo;
        this.userAccountRepo = userAccountRepo;
        this.notificationRepo = notificationRepo;
        this.companyNotificationService = companyNotificationService;
        this.contractService = contractService;
        this.contractRepo = contractRepo;
        this.auditLogService = auditLogService;
        this.investorWorkspaceService = investorWorkspaceService;
        this.actingReqRepo = actingReqRepo;
    }

    // ==================== IDENTITY BRIDGE ====================

    @Transactional
    public CastingCompany resolveOrCreateCastingCompany(UserAccount castingUser) {
        return companyRepo.findByCompanyEmailIgnoreCase(castingUser.getEmail())
                .orElseGet(() -> {
                    CastingCompany c = new CastingCompany();
                    c.setRepresentativeName(castingUser.getFullName());
                    c.setPasswordHash("BRIDGED_USER_ACCOUNT");
                    c.setCompanyName(notBlank(castingUser.getOrganizationName()) ? castingUser.getOrganizationName() : castingUser.getFullName() + " Studio");
                    c.setCompanyLogoPath("/images/default-studio.png");
                    c.setCompanyEmail(castingUser.getEmail());
                    c.setContactNumber(notBlank(castingUser.getPhone()) ? castingUser.getPhone() : "+91 9000000000");
                    c.setCompanyAddress(notBlank(castingUser.getCity()) ? castingUser.getCity() : "Mumbai, India");
                    c.setCity(notBlank(castingUser.getCity()) ? castingUser.getCity() : "Mumbai");
                    c.setState("Maharashtra");
                    c.setCountry("India");
                    c.setCompanyDescription(notBlank(castingUser.getPortfolioOrBio()) ? castingUser.getPortfolioOrBio() : "Casting & Production Studio");
                    boolean approved = castingUser.getVerificationStatus() == null || castingUser.getVerificationStatus() == VerificationStatus.APPROVED;
                    c.setAccountStatus(approved ? "Approved" : "Pending");
                    c.setDocumentVerification(approved ? "Verified" : "Pending");
                    c.setEmailVerification("Verified");
                    c.setVerifiedBadge(approved);
                    return companyRepo.save(c);
                });
    }

    @Transactional
    public ArtistProfile resolveOrCreateArtistProfile(UserAccount actorUser) {
        return artistRepo.findByEmailIgnoreCase(actorUser.getEmail())
                .orElseGet(() -> {
                    ArtistProfile a = new ArtistProfile();
                    a.setFullName(actorUser.getFullName());
                    a.setEmail(actorUser.getEmail());
                    a.setPhone(actorUser.getPhone());
                    a.setCategory(notBlank(actorUser.getProfessionalCategory()) ? actorUser.getProfessionalCategory() : "Actor");
                    a.setGender(notBlank(actorUser.getGender()) ? actorUser.getGender() : "Any");
                    a.setAge(actorUser.getActingStartAge() != null ? actorUser.getActingStartAge() : 25);
                    a.setCity(notBlank(actorUser.getCity()) ? actorUser.getCity() : "Mumbai");
                    a.setAgencyName(notBlank(actorUser.getOrganizationName()) ? actorUser.getOrganizationName() : "Independent");
                    a.setExpertise(notBlank(actorUser.getExperienceCategory()) ? actorUser.getExperienceCategory() : "Experienced");
                    a.setLanguages("Hindi, English");
                    a.setBio(actorUser.getPortfolioOrBio());
                    a.setAvatarUrl(notBlank(actorUser.getProfilePhotoFileName()) ? "/api/auth/actors/photo/" + actorUser.getProfilePhotoFileName() : "/images/default-avatar.png");
                    a.setHasVideo(false);
                    a.setShowcaseBadge(false);
                    a.setPlatinumTier(false);
                    a.setFeaturedTier(false);
                    return artistRepo.save(a);
                });
    }

    private Optional<UserAccount> findActorUser(Long artistId) {
        return artistRepo.findById(artistId)
                .map(ArtistProfile::getEmail)
                .filter(Objects::nonNull)
                .flatMap(email -> {
                    String norm = email.trim().toLowerCase(java.util.Locale.ROOT);
                    return userAccountRepo.findByEmailAndRole(norm, UserRole.ACTOR)
                            .or(() -> userAccountRepo.findByEmailAndRole(norm, UserRole.INFLUENCER));
                });
    }

    private Optional<UserAccount> findCastingUser(Long companyId) {
        return companyRepo.findById(companyId)
                .map(CastingCompany::getCompanyEmail)
                .filter(Objects::nonNull)
                .flatMap(email -> userAccountRepo.findByEmailAndRole(email.trim().toLowerCase(), UserRole.CASTING));
    }

    // ==================== CASTING COMPANY OPERATIONS ====================

    @Transactional
    public Map<String, Object> getCastingOverview(UserAccount castingUser) {
        CastingCompany company = resolveOrCreateCastingCompany(castingUser);
        List<CastingProject> projects = projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId());
        List<Long> pIds = projects.stream().map(CastingProject::getId).toList();
        List<ProjectApplication> apps = pIds.isEmpty() ? List.of() : applicationRepo.findByProjectIdInOrderByAppliedAtDesc(pIds);
        List<AuditionSchedule> auditions = auditionRepo.findByCompanyIdOrderByAuditionDateAscIdDesc(company.getId());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("companyId", company.getId());
        out.put("companyName", company.getCompanyName());
        out.put("totalProjects", projects.size());
        out.put("activeCalls", projects.stream().filter(p -> "ACTIVE".equalsIgnoreCase(p.getStatus()) || "PUBLISHED".equalsIgnoreCase(p.getStatus())).count());
        out.put("totalApplications", apps.size());
        out.put("shortlistedCount", apps.stream().filter(a -> "SHORTLISTED".equalsIgnoreCase(a.getStatus())).count());
        out.put("selectedCount", apps.stream().filter(a -> "SELECTED".equalsIgnoreCase(a.getStatus())).count());
        out.put("auditionsCount", auditions.size());
        out.put("contractsCount", contractRepo.findByPartyId(castingUser.getId()).size());
        return out;
    }

    @Transactional
    public List<Map<String, Object>> listCompanyProjects(UserAccount castingUser) {
        CastingCompany company = resolveOrCreateCastingCompany(castingUser);
        return projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId()).stream()
                .map(this::toProjectMap).toList();
    }

    @Transactional
    public Map<String, Object> saveProject(UserAccount castingUser, Long id, Map<String, Object> body) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Casting Companies cannot create movie projects. Projects are created automatically when you accept a Production House Face Request.");
        }
        CastingCompany company = resolveOrCreateCastingCompany(castingUser);
        CastingProject p = projectRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting project not found."));

        p.setCompanyId(company.getId());
        p.setProjectTitle(reqStr(body.get("projectTitle"), "projectTitle"));
        p.setProjectType(strOr(body.get("projectType"), "Feature Film"));
        p.setProductionHouseName(strOr(body.get("productionHouseName"), company.getCompanyName()));
        p.setCastingCompanyName(company.getCompanyName());
        p.setProjectDetails(strOr(body.get("projectDetails"), "Casting requirement"));
        p.setTargetCategory(strOr(body.get("targetCategory"), "Actor"));
        p.setTargetGender(strOr(body.get("targetGender"), "Any"));
        p.setCharacterName(strOr(body.get("characterName"), p.getTargetCategory()));
        p.setRoleDescription(strOr(body.get("roleDescription"), p.getProjectDetails()));
        p.setLocation(strOr(body.get("location"), company.getCity()));
        p.setBudget(strOr(body.get("budget"), "Negotiable"));
        p.setAuditionType(strOr(body.get("auditionType"), "Online"));
        if (body.get("auditionDate") != null && !String.valueOf(body.get("auditionDate")).isBlank()) {
            p.setAuditionDate(LocalDate.parse(String.valueOf(body.get("auditionDate")).trim()));
        }
        if (body.get("lastDateToApply") != null && !String.valueOf(body.get("lastDateToApply")).isBlank()) {
            p.setLastDateToApply(LocalDate.parse(String.valueOf(body.get("lastDateToApply")).trim()));
        }
        String st = strOr(body.get("status"), "ACTIVE").toUpperCase();
        if ("PUBLISHED".equals(st)) st = "ACTIVE";
        p.setStatus(st);
        boolean openInv = Boolean.TRUE.equals(body.get("openForInvestment"))
                || "true".equalsIgnoreCase(String.valueOf(body.get("openForInvestment")));
        p.setOpenForInvestment(openInv);
        if (body.containsKey("fundingGoal") && body.get("fundingGoal") != null && !String.valueOf(body.get("fundingGoal")).isBlank()) {
            p.setFundingGoal(new BigDecimal(String.valueOf(body.get("fundingGoal")).trim().replace(",", "")));
        }
        if (body.containsKey("equityOrRevShareTerms")) p.setEquityOrRevShareTerms(strOr(body.get("equityOrRevShareTerms"), null));
        if (body.containsKey("productionStage")) p.setProductionStage(strOr(body.get("productionStage"), null));
        if (body.containsKey("expectedTimeline")) p.setExpectedTimeline(strOr(body.get("expectedTimeline"), null));
        if (body.containsKey("logline")) p.setLogline(strOr(body.get("logline"), null));
        if (body.containsKey("pitchDeckUrl")) p.setPitchDeckUrl(strOr(body.get("pitchDeckUrl"), null));
        CastingProject saved = projectRepo.save(p);
        if (saved.isOpenForInvestment()) {
            investorWorkspaceService.notifyInvestorsOfOpenProject(saved, company);
        }

        auditLogService.record(castingUser, id == null ? "CASTING_PROJECT_CREATED" : "CASTING_PROJECT_UPDATED",
                "CASTING_PROJECTS", saved.getId(), null, saved.getStatus(),
                "Saved casting call: " + saved.getProjectTitle());
        return toProjectMap(saved);
    }

    @Transactional
    public Map<String, Object> updateProjectStatus(UserAccount castingUser, Long id, String statusRaw) {
        CastingCompany company = resolveOrCreateCastingCompany(castingUser);
        CastingProject p = projectRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting project not found."));
        String prev = p.getStatus();
        String next = statusRaw == null ? "ACTIVE" : statusRaw.trim().toUpperCase();
        if ("PUBLISHED".equals(next)) next = "ACTIVE";
        if (!Set.of("DRAFT", "ACTIVE", "PAUSED", "CLOSED", "COMPLETED", "CANCELLED").contains(next)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid project status: " + next);
        }
        p.setStatus(next);
        if ("COMPLETED".equals(next)) {
            p.setProjectStage("Completed");
        } else if ("CLOSED".equals(next)) {
            p.setProjectStage("Closed");
        } else if ("ACTIVE".equals(next)
                && ("Completed".equalsIgnoreCase(p.getProjectStage()) || "Closed".equalsIgnoreCase(p.getProjectStage()))) {
            p.setProjectStage("Casting Open");
        }
        CastingProject saved = projectRepo.save(p);
        if (saved.isOpenForInvestment()) {
            investorWorkspaceService.notifyInvestorsOfOpenProject(saved, company);
        }
        auditLogService.record(castingUser, "CASTING_PROJECT_STATUS", "CASTING_PROJECTS", saved.getId(), prev, next,
                "Project " + saved.getProjectTitle() + " status changed to " + next);
        return toProjectMap(saved);
    }

    public List<Map<String, Object>> searchProfessionals(String category, String skills, String city, String q) {
        String catF = notBlank(category) ? category.trim().toLowerCase() : null;
        String skF = notBlank(skills) ? skills.trim().toLowerCase() : null;
        String cityF = notBlank(city) ? city.trim().toLowerCase() : null;
        String qF = notBlank(q) ? q.trim().toLowerCase() : null;

        Map<String, ArtistProfile> byEmail = artistRepo.findAll().stream()
                .filter(a -> a.getEmail() != null)
                .collect(Collectors.toMap(a -> a.getEmail().toLowerCase(), Function.identity(), (a, b) -> a));

        return userAccountRepo.findByRoleInOrderByIdDesc(List.of(UserRole.ACTOR)).stream()
                .filter(u -> !u.isSuspended())
                .map(u -> {
                    ArtistProfile ap = byEmail.get(u.getEmail().toLowerCase());
                    String cat = ap != null ? ap.getCategory() : strOr(u.getProfessionalCategory(), "Actor");
                    String loc = ap != null ? ap.getCity() : strOr(u.getCity(), "");
                    String bio = ap != null && notBlank(ap.getBio()) ? ap.getBio() : strOr(u.getPortfolioOrBio(), "");
                    String exp = ap != null ? ap.getExpertise() : strOr(u.getExperienceCategory(), "");

                    if (catF != null && !cat.toLowerCase().contains(catF)) return null;
                    if (cityF != null && !loc.toLowerCase().contains(cityF)) return null;
                    if (skF != null && !bio.toLowerCase().contains(skF) && !cat.toLowerCase().contains(skF)) return null;
                    if (qF != null && !u.getFullName().toLowerCase().contains(qF) && !bio.toLowerCase().contains(qF)) return null;

                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("userId", u.getId());
                    m.put("artistId", ap != null ? ap.getId() : null);
                    m.put("fullName", u.getFullName());
                    m.put("category", cat);
                    m.put("city", loc);
                    m.put("experience", exp);
                    m.put("bio", bio);
                    m.put("verificationStatus", u.getVerificationStatus() == null ? "APPROVED" : u.getVerificationStatus().name());
                    return m;
                })
                .filter(Objects::nonNull)
                .toList();
    }

    @Transactional
    public List<Map<String, Object>> listCompanyApplications(UserAccount castingUser, Long projectId) {
        CastingCompany company = resolveOrCreateCastingCompany(castingUser);
        List<CastingProject> projects = projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId());
        Map<Long, CastingProject> projMap = projects.stream().collect(Collectors.toMap(CastingProject::getId, Function.identity()));
        if (projMap.isEmpty()) return List.of();
        if (projectId != null && !projMap.containsKey(projectId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Project does not belong to your Casting Studio.");
        }
        List<Long> targetIds = projectId != null ? List.of(projectId) : new ArrayList<>(projMap.keySet());
        Map<Long, ArtistProfile> artistMap = artistRepo.findAll().stream().collect(Collectors.toMap(ArtistProfile::getId, Function.identity()));

        return applicationRepo.findByProjectIdInOrderByAppliedAtDesc(targetIds).stream()
                .map(a -> toApplicationMap(a, projMap.get(a.getProjectId()), artistMap.get(a.getArtistId()), company))
                .toList();
    }

    @Transactional
    public Map<String, Object> updateApplicationStatus(UserAccount castingUser, Long applicationId, String statusRaw, String reason) {
        CastingCompany company = resolveOrCreateCastingCompany(castingUser);
        ProjectApplication app = applicationRepo.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        CastingProject project = projectRepo.findByIdAndCompanyId(app.getProjectId(), company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied for this application."));

        String prev = app.getStatus();
        String next = statusRaw == null ? "" : statusRaw.trim().toUpperCase();
        Set<String> allowed = Set.of("SUBMITTED", "APPLIED", "UNDER_REVIEW", "SHORTLISTED", "AUDITION_SCHEDULED", "SELECTED", "REJECTED", "NOT_SELECTED");
        if (!allowed.contains(next)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid application status: " + next);
        }
        if ("SELECTED".equals(prev) && "APPLIED".equals(next)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot revert a SELECTED application back to APPLIED.");
        }
        app.setStatus(next);
        if (notBlank(reason)) app.setInternalComment(reason.trim());
        app.setUpdatedAt(LocalDateTime.now());
        ProjectApplication saved = applicationRepo.save(app);

        auditLogService.record(castingUser, "CASTING_APPLICATION_" + next, "CASTING_APPLICATIONS", saved.getId(), prev, next,
                "Updated application #" + saved.getId() + " for " + project.getProjectTitle());
        findActorUser(saved.getArtistId()).ifPresent(actor -> notifyUser(actor,
                "Casting Application " + next,
                company.getCompanyName() + " updated your application for '" + project.getProjectTitle() + "' to " + next + (notBlank(reason) ? " (" + reason + ")" : "."),
                "CASTING_APP_" + next, saved.getId()));

        ArtistProfile ap = artistRepo.findById(saved.getArtistId()).orElse(null);
        return toApplicationMap(saved, project, ap, company);
    }

    @Transactional
    public List<Map<String, Object>> listCompanyAuditions(UserAccount castingUser) {
        CastingCompany company = resolveOrCreateCastingCompany(castingUser);
        Map<Long, CastingProject> projMap = projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId())
                .stream().collect(Collectors.toMap(CastingProject::getId, Function.identity()));
        Map<Long, ArtistProfile> artistMap = artistRepo.findAll().stream().collect(Collectors.toMap(ArtistProfile::getId, Function.identity()));
        return auditionRepo.findByCompanyIdOrderByAuditionDateAscIdDesc(company.getId()).stream()
                .map(au -> toAuditionMap(au, projMap.get(au.getProjectId()), artistMap.get(au.getArtistId()), company))
                .toList();
    }

    @Transactional
    public Map<String, Object> scheduleAudition(UserAccount castingUser, Map<String, Object> body) {
        CastingCompany company = resolveOrCreateCastingCompany(castingUser);
        Long appId = toLong(body.get("applicationId"));
        if (appId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "applicationId is required.");
        ProjectApplication app = applicationRepo.findById(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        CastingProject project = projectRepo.findByIdAndCompanyId(app.getProjectId(), company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Project does not belong to your studio."));

        LocalDate date = LocalDate.parse(reqStr(body.get("auditionDate"), "auditionDate"));
        String time = reqStr(body.get("auditionTime"), "auditionTime");
        boolean conflict = auditionRepo.findByArtistIdOrderByAuditionDateAscIdDesc(app.getArtistId()).stream()
                .anyMatch(x -> date.equals(x.getAuditionDate()) && time.equalsIgnoreCase(x.getAuditionTime())
                        && !"CANCELLED".equalsIgnoreCase(x.getStatus()) && !"DECLINED".equalsIgnoreCase(x.getStatus()));
        if (conflict) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Conflicting audition schedule exists for this candidate at " + date + " " + time);
        }

        AuditionSchedule au = new AuditionSchedule();
        au.setCompanyId(company.getId());
        au.setProjectId(project.getId());
        au.setArtistId(app.getArtistId());
        au.setApplicationId(app.getId());
        au.setRoleName(app.getRoleName());
        au.setAuditionMode(strOr(body.get("auditionMode"), "Online"));
        au.setAuditionDate(date);
        au.setAuditionTime(time);
        au.setLocationOrLink(strOr(body.get("locationOrLink"), "Online Video Link"));
        au.setInvitationMessage(strOr(body.get("invitationMessage"), "You are invited for an audition."));
        au.setStatus("INVITED");
        au.setCreatedAt(LocalDateTime.now());
        au.setUpdatedAt(LocalDateTime.now());
        AuditionSchedule saved = auditionRepo.save(au);

        app.setStatus("AUDITION_SCHEDULED");
        app.setUpdatedAt(LocalDateTime.now());
        applicationRepo.save(app);

        auditLogService.record(castingUser, "AUDITION_SCHEDULED", "CASTING_AUDITIONS", saved.getId(), null, "INVITED",
                "Scheduled audition for " + project.getProjectTitle() + " on " + date + " " + time);
        findActorUser(app.getArtistId()).ifPresent(actor -> notifyUser(actor,
                "Audition Invitation — " + project.getProjectTitle(),
                company.getCompanyName() + " invited you for an audition on " + date + " at " + time + " (" + au.getLocationOrLink() + ").",
                "AUDITION_INVITATION", saved.getId()));

        ArtistProfile ap = artistRepo.findById(app.getArtistId()).orElse(null);
        return toAuditionMap(saved, project, ap, company);
    }

    @Transactional
    public Map<String, Object> updateAudition(UserAccount castingUser, Long auditionId, Map<String, Object> body) {
        CastingCompany company = resolveOrCreateCastingCompany(castingUser);
        AuditionSchedule au = auditionRepo.findByIdAndCompanyId(auditionId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audition not found."));
        String prev = au.getStatus();
        if (body.get("auditionDate") != null && !String.valueOf(body.get("auditionDate")).isBlank()) {
            au.setAuditionDate(LocalDate.parse(String.valueOf(body.get("auditionDate")).trim()));
        }
        if (body.get("auditionTime") != null && !String.valueOf(body.get("auditionTime")).isBlank()) {
            au.setAuditionTime(String.valueOf(body.get("auditionTime")).trim());
        }
        if (body.get("locationOrLink") != null) au.setLocationOrLink(String.valueOf(body.get("locationOrLink")));
        if (body.get("feedback") != null) au.setFeedback(String.valueOf(body.get("feedback")));
        String next = body.get("status") != null ? String.valueOf(body.get("status")).trim().toUpperCase() : prev;
        au.setStatus(next);
        if (!"RESCHEDULE_REQUESTED".equalsIgnoreCase(next)) {
            au.setRescheduleRequestedDate(null);
            au.setRescheduleRequestedTime(null);
            au.setRescheduleReason(null);
        }
        au.setUpdatedAt(LocalDateTime.now());
        AuditionSchedule saved = auditionRepo.save(au);

        auditLogService.record(castingUser, "AUDITION_UPDATED", "CASTING_AUDITIONS", saved.getId(), prev, next,
                "Audition #" + saved.getId() + " updated to " + next);
        findActorUser(saved.getArtistId()).ifPresent(actor -> notifyUser(actor,
                "Audition " + next,
                "Your audition on " + saved.getAuditionDate() + " is now " + next + ".",
                "AUDITION_" + next, saved.getId()));

        CastingProject proj = projectRepo.findById(saved.getProjectId()).orElse(null);
        ArtistProfile ap = artistRepo.findById(saved.getArtistId()).orElse(null);
        return toAuditionMap(saved, proj, ap, company);
    }

    @Transactional
    public Map<String, Object> finalizeSelectionAndContract(UserAccount castingUser, Map<String, Object> body) {
        Long appId = toLong(body.get("applicationId"));
        if (appId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "applicationId is required.");
        String decision = strOr(body.get("decision"), "SELECTED").toUpperCase();
        if (!"SELECTED".equals(decision) && !"NOT_SELECTED".equals(decision)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "decision must be SELECTED or NOT_SELECTED.");
        }
        Map<String, Object> appRes = updateApplicationStatus(castingUser, appId, decision, strOr(body.get("notes"), null));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("application", appRes);

        if ("SELECTED".equals(decision) && Boolean.parseBoolean(String.valueOf(body.getOrDefault("createContract", "true")))) {
            ProjectApplication app = applicationRepo.findById(appId).orElseThrow();
            Optional<UserAccount> actorOpt = findActorUser(app.getArtistId());
            if (actorOpt.isPresent()) {
                Map<String, Object> cBody = new LinkedHashMap<>();
                cBody.put("contractType", "CASTING_ARTIST");
                cBody.put("relatedModule", "CASTING_PROJECT");
                cBody.put("relatedRecordId", app.getProjectId());
                cBody.put("secondPartyId", actorOpt.get().getId());
                cBody.put("serviceDetails", strOr(body.get("serviceDetails"), "Role: " + app.getRoleName()));
                BigDecimal agreedAmt = body.get("agreedAmount") != null
                        ? new BigDecimal(String.valueOf(body.get("agreedAmount")))
                        : BigDecimal.ZERO;
                cBody.put("agreedAmount", agreedAmt);
                cBody.put("termsAndConditions", strOr(body.get("termsAndConditions"), "Standard Casting Production Artist Agreement."));
                cBody.put("contractStatus", "SENT");
                Map<String, Object> createdContract = contractService.createContract(castingUser, cBody);
                out.put("contract", createdContract);

                if (agreedAmt.compareTo(BigDecimal.ZERO) > 0
                        && Boolean.parseBoolean(String.valueOf(body.getOrDefault("createPaymentRecord", "true")))
                        && paymentService != null && paymentRecordRepo != null) {
                    List<com.example.demo.model.PlatformPaymentRecord> existing = paymentRecordRepo
                            .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("CASTING_PROJECT", app.getProjectId()).stream()
                            .filter(pr -> pr.getReceiver() != null && Objects.equals(pr.getReceiver().getId(), actorOpt.get().getId()))
                            .filter(pr -> !"PAID".equalsIgnoreCase(pr.getPaymentStatus()))
                            .toList();
                    if (!existing.isEmpty()) {
                        com.example.demo.model.PlatformPaymentRecord pr = existing.get(0);
                        BigDecimal paidSoFar = pr.getPaidAmount() != null ? pr.getPaidAmount() : BigDecimal.ZERO;
                        pr.setTotalAmount(agreedAmt);
                        pr.setPendingAmount(agreedAmt.subtract(paidSoFar).max(BigDecimal.ZERO));
                        pr.setUpdatedAt(LocalDateTime.now());
                        paymentRecordRepo.save(pr);
                    } else {
                        Map<String, Object> payBody = new LinkedHashMap<>();
                        payBody.put("receiverId", actorOpt.get().getId());
                        payBody.put("relatedModule", "CASTING_PROJECT");
                        payBody.put("relatedRecordId", app.getProjectId());
                        payBody.put("totalAmount", agreedAmt);
                        payBody.put("advanceAmount", BigDecimal.ZERO);
                        payBody.put("paidAmount", BigDecimal.ZERO);
                        payBody.put("paymentStatus", "PENDING");
                        payBody.put("description", "Casting Role Fee: " + app.getRoleName()
                                + (createdContract.get("contractNumber") != null ? " (" + createdContract.get("contractNumber") + ")" : ""));
                        out.put("payment", paymentService.createRecord(castingUser, payBody));
                    }
                }
            }
        }
        return out;
    }

    // ==================== PROFESSIONAL (ACTOR) OPERATIONS ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPublishedOpportunities(String category, String location, String q) {
        String catF = notBlank(category) ? category.trim().toLowerCase() : null;
        String locF = notBlank(location) ? location.trim().toLowerCase() : null;
        String qF = notBlank(q) ? q.trim().toLowerCase() : null;
        LocalDate today = LocalDate.now();

        Map<Long, CastingCompany> approved = companyRepo.findAll().stream()
                .filter(c -> "Approved".equalsIgnoreCase(c.getAccountStatus()) && !"Suspended".equalsIgnoreCase(c.getAccountSuspension()))
                .collect(Collectors.toMap(CastingCompany::getId, Function.identity()));

        List<Map<String, Object>> out = new ArrayList<>();
        actingReqRepo.findByStatusIgnoreCaseOrderByIdDesc("PUBLISHED").stream()
                .filter(r -> r.getProject() != null && approved.containsKey(r.getCompanyId()))
                .filter(r -> r.getProject().getSourceFaceRequestId() == null)
                .filter(r -> !"CLOSED".equalsIgnoreCase(r.getProject().getStatus()))
                .filter(r -> r.getApplicationDeadline() == null || !r.getApplicationDeadline().isBefore(today))
                .filter(r -> locF == null || (r.getLocation() != null && r.getLocation().toLowerCase().contains(locF)))
                .filter(r -> qF == null || (r.getCharacterName() != null && r.getCharacterName().toLowerCase().contains(qF))
                        || (r.getRequiredSkills() != null && r.getRequiredSkills().toLowerCase().contains(qF))
                        || (r.getProject().getProjectTitle() != null && r.getProject().getProjectTitle().toLowerCase().contains(qF)))
                .forEach(r -> {
                    CastingProject p = r.getProject();
                    Map<String, Object> m = toProjectMap(p);
                    m.put("actingRequirementId", r.getId());
                    m.put("characterName", r.getCharacterName());
                    m.put("roleName", r.getCharacterName());
                    m.put("genderPreference", r.getGenderPreference());
                    m.put("ageRange", r.getAgeMin() + "-" + r.getAgeMax());
                    m.put("language", r.getLanguage());
                    m.put("actingExperience", r.getActingExperience());
                    m.put("requiredSkills", r.getRequiredSkills());
                    m.put("remuneration", r.getRemuneration());
                    m.put("remunerationBasis", r.getRemunerationBasis());
                    m.put("artistsRequiredCount", r.getArtistsRequiredCount());
                    m.put("applicationDeadline", r.getApplicationDeadline() != null ? r.getApplicationDeadline().toString() : "");
                    m.put("companyName", approved.get(r.getCompanyId()).getCompanyName());
                    out.add(m);
                });

        projectRepo.findAll().stream()
                .filter(p -> p.getSourceFaceRequestId() == null)
                .filter(p -> "ACTIVE".equalsIgnoreCase(p.getStatus()) || "PUBLISHED".equalsIgnoreCase(p.getStatus()))
                .filter(p -> approved.containsKey(p.getCompanyId()))
                .filter(p -> p.getLastDateToApply() == null || !p.getLastDateToApply().isBefore(today))
                .filter(p -> catF == null || (p.getTargetCategory() != null && p.getTargetCategory().toLowerCase().contains(catF)))
                .filter(p -> locF == null || (p.getLocation() != null && p.getLocation().toLowerCase().contains(locF)))
                .filter(p -> qF == null || (p.getProjectTitle() != null && p.getProjectTitle().toLowerCase().contains(qF))
                        || (p.getProjectDetails() != null && p.getProjectDetails().toLowerCase().contains(qF)))
                .sorted(Comparator.comparing(CastingProject::getId).reversed())
                .forEach(p -> {
                    Map<String, Object> m = toProjectMap(p);
                    m.put("companyName", approved.get(p.getCompanyId()).getCompanyName());
                    out.add(m);
                });
        return out;
    }

    @Transactional
    public Map<String, Object> applyToProject(UserAccount actorUser, Long projectId, String coverMessage) {
        return applyToProject(actorUser, projectId, null, coverMessage);
    }

    @Transactional
    public Map<String, Object> applyToProject(UserAccount actorUser, Long projectId, Long actingRequirementId, String coverMessage) {
        ArtistProfile artist = resolveOrCreateArtistProfile(actorUser);
        CastingProject project = projectRepo.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting project not found."));
        if (!"ACTIVE".equalsIgnoreCase(project.getStatus()) && !"PUBLISHED".equalsIgnoreCase(project.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This casting call is not accepting applications.");
        }
        if (project.getLastDateToApply() != null && project.getLastDateToApply().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Application deadline has passed.");
        }
        if (actingRequirementId != null) {
            if (applicationRepo.findByActingRequirementIdAndArtistId(actingRequirementId, artist.getId()).isPresent()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already applied to this acting requirement.");
            }
        } else if (applicationRepo.findFirstByProjectIdAndArtistIdOrderByIdDesc(projectId, artist.getId()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already applied to this casting call.");
        }

        String roleName = notBlank(project.getCharacterName()) ? project.getCharacterName() : strOr(project.getTargetCategory(), "Artist");
        if (actingRequirementId != null) {
            ActingRequirement req = actingReqRepo.findById(actingRequirementId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Acting requirement not found."));
            roleName = req.getCharacterName();
        }

        ProjectApplication app = new ProjectApplication();
        app.setProjectId(projectId);
        app.setActingRequirementId(actingRequirementId);
        app.setArtistId(artist.getId());
        app.setRoleName(roleName);
        app.setStatus("SUBMITTED");
        app.setInternalComment(coverMessage);
        app.setAppliedAt(LocalDateTime.now());
        app.setUpdatedAt(LocalDateTime.now());
        ProjectApplication saved = applicationRepo.save(app);

        auditLogService.record(actorUser, "CASTING_APPLICATION_SUBMITTED", "CASTING_APPLICATIONS", saved.getId(), null, "SUBMITTED",
                "Professional applied to project " + project.getProjectTitle());
        CastingCompany company = companyRepo.findById(project.getCompanyId()).orElse(null);
        findCastingUser(project.getCompanyId()).ifPresent(cu -> notifyUser(cu,
                "New Casting Application (" + project.getProjectTitle() + ")",
                actorUser.getFullName() + " applied for " + app.getRoleName() + ".",
                "CASTING_NEW_APPLICATION", saved.getId()));
        if (company != null) {
            companyNotificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                    "New Application: " + project.getProjectTitle(),
                    actorUser.getFullName() + " applied for " + app.getRoleName());
        }
        return toApplicationMap(saved, project, artist, company);
    }

    @Transactional
    public List<Map<String, Object>> listMyApplications(UserAccount actorUser) {
        ArtistProfile artist = resolveOrCreateArtistProfile(actorUser);
        Map<Long, CastingProject> projMap = projectRepo.findAll().stream().collect(Collectors.toMap(CastingProject::getId, Function.identity()));
        Map<Long, CastingCompany> compMap = companyRepo.findAll().stream().collect(Collectors.toMap(CastingCompany::getId, Function.identity()));
        return applicationRepo.findByArtistIdOrderByAppliedAtDesc(artist.getId()).stream()
                .map(a -> {
                    CastingProject p = projMap.get(a.getProjectId());
                    CastingCompany c = p != null ? compMap.get(p.getCompanyId()) : null;
                    return toApplicationMap(a, p, artist, c);
                }).toList();
    }

    @Transactional
    public List<Map<String, Object>> listMyAuditions(UserAccount actorUser) {
        ArtistProfile artist = resolveOrCreateArtistProfile(actorUser);
        Map<Long, CastingProject> projMap = projectRepo.findAll().stream().collect(Collectors.toMap(CastingProject::getId, Function.identity()));
        Map<Long, CastingCompany> compMap = companyRepo.findAll().stream().collect(Collectors.toMap(CastingCompany::getId, Function.identity()));
        return auditionRepo.findByArtistIdOrderByAuditionDateAscIdDesc(artist.getId()).stream()
                .map(au -> toAuditionMap(au, projMap.get(au.getProjectId()), artist, compMap.get(au.getCompanyId())))
                .toList();
    }

    @Transactional
    public Map<String, Object> respondToAudition(UserAccount actorUser, Long auditionId, String actionRaw, String reason) {
        ArtistProfile artist = resolveOrCreateArtistProfile(actorUser);
        AuditionSchedule au = auditionRepo.findByIdAndArtistId(auditionId, artist.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Audition invitation not found for your account."));
        String action = actionRaw == null ? "" : actionRaw.trim().toUpperCase();
        String prev = au.getStatus();
        String next;
        if ("ACCEPT".equals(action) || "ACCEPTED".equals(action)) next = "ACCEPTED";
        else if ("DECLINE".equals(action) || "DECLINED".equals(action)) next = "DECLINED";
        else throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action must be ACCEPT or DECLINE.");

        au.setStatus(next);
        if (notBlank(reason)) au.setFeedback(reason.trim());
        au.setUpdatedAt(LocalDateTime.now());
        AuditionSchedule saved = auditionRepo.save(au);

        auditLogService.record(actorUser, "AUDITION_" + next, "CASTING_AUDITIONS", saved.getId(), prev, next,
                "Professional " + next.toLowerCase() + " audition #" + saved.getId());
        findCastingUser(saved.getCompanyId()).ifPresent(cu -> notifyUser(cu,
                "Audition Invitation " + next,
                actorUser.getFullName() + " " + next.toLowerCase() + " the audition on " + saved.getAuditionDate() + ".",
                "AUDITION_" + next, saved.getId()));

        CastingProject p = projectRepo.findById(saved.getProjectId()).orElse(null);
        CastingCompany c = companyRepo.findById(saved.getCompanyId()).orElse(null);
        return toAuditionMap(saved, p, artist, c);
    }

    public List<Map<String, Object>> listMyNotifications(UserAccount user) {
        return notificationRepo.findByRecipientOrderByCreatedAtDesc(user).stream()
                .filter(n -> {
                    String t = n.getType() == null ? "" : n.getType().trim().toUpperCase(java.util.Locale.ROOT);
                    return t.startsWith("CASTING_") || t.startsWith("AUDITION_") || t.startsWith("CONTRACT_") || t.startsWith("ACTOR_PAYMENT_");
                })
                .map(n -> Map.<String, Object>of(
                        "id", n.getId(), "title", n.getTitle(), "message", n.getMessage(),
                        "type", n.getType(), "read", n.isReadFlag(),
                        "referenceId", n.getReferenceId() == null ? 0L : n.getReferenceId(),
                        "createdAt", n.getCreatedAt() == null ? "" : n.getCreatedAt().toString()
                )).toList();
    }

    @Transactional
    public void markNotificationRead(UserAccount user, Long id) {
        notificationRepo.findById(id).ifPresent(n -> {
            if (n.getRecipient().getId().equals(user.getId())) {
                n.setReadFlag(true);
                notificationRepo.save(n);
            }
        });
    }

    private Map<String, Object> toProjectMap(CastingProject p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("companyId", p.getCompanyId());
        m.put("projectTitle", p.getProjectTitle());
        m.put("projectType", p.getProjectType());
        m.put("castingCompanyName", p.getCastingCompanyName());
        m.put("targetCategory", p.getTargetCategory());
        m.put("characterName", p.getCharacterName());
        m.put("location", p.getLocation());
        m.put("budget", p.getBudget());
        m.put("auditionType", p.getAuditionType());
        m.put("auditionDate", p.getAuditionDate() == null ? "" : p.getAuditionDate().toString());
        m.put("lastDateToApply", p.getLastDateToApply() == null ? "" : p.getLastDateToApply().toString());
        m.put("projectDetails", p.getProjectDetails());
        m.put("status", p.getStatus());
        m.put("openForInvestment", p.isOpenForInvestment());
        m.put("fundingGoal", p.getFundingGoal());
        m.put("amountRaised", p.getAmountRaised() != null ? p.getAmountRaised() : BigDecimal.ZERO);
        m.put("equityOrRevShareTerms", p.getEquityOrRevShareTerms());
        m.put("productionStage", p.getProductionStage());
        m.put("expectedTimeline", p.getExpectedTimeline());
        m.put("logline", p.getLogline());
        m.put("pitchDeckUrl", p.getPitchDeckUrl());
        return m;
    }

    private Map<String, Object> toApplicationMap(ProjectApplication a, CastingProject p, ArtistProfile ap, CastingCompany c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("projectId", a.getProjectId());
        m.put("projectTitle", p != null ? p.getProjectTitle() : a.getRoleName());
        m.put("companyName", c != null ? c.getCompanyName() : "");
        m.put("artistId", a.getArtistId());
        m.put("artistName", ap != null ? ap.getFullName() : "Artist #" + a.getArtistId());
        m.put("artistEmail", ap != null ? ap.getEmail() : "");
        m.put("artistCategory", ap != null ? ap.getCategory() : "");
        m.put("artistCity", ap != null ? ap.getCity() : "");
        m.put("roleName", a.getRoleName());
        m.put("status", a.getStatus());
        m.put("notes", a.getInternalComment());
        m.put("appliedAt", a.getAppliedAt() == null ? "" : a.getAppliedAt().toString());
        m.put("updatedAt", a.getUpdatedAt() == null ? "" : a.getUpdatedAt().toString());
        return m;
    }

    private Map<String, Object> toAuditionMap(AuditionSchedule au, CastingProject p, ArtistProfile ap, CastingCompany c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", au.getId());
        m.put("projectId", au.getProjectId());
        m.put("projectTitle", p != null ? p.getProjectTitle() : "Casting Project");
        m.put("projectType", p != null && p.getProjectType() != null ? p.getProjectType() : "Movie");
        m.put("companyName", c != null ? c.getCompanyName() : "");
        m.put("artistId", au.getArtistId());
        m.put("artistName", ap != null ? ap.getFullName() : "Artist #" + au.getArtistId());
        m.put("applicationId", au.getApplicationId());
        m.put("roleName", au.getRoleName());
        m.put("auditionMode", au.getAuditionMode());
        m.put("auditionDate", au.getAuditionDate() == null ? "" : au.getAuditionDate().toString());
        m.put("auditionTime", au.getAuditionTime());
        m.put("locationOrLink", au.getLocationOrLink());
        m.put("invitationMessage", au.getInvitationMessage());
        m.put("status", au.getStatus());
        m.put("feedback", au.getFeedback());
        return m;
    }

    private void notifyUser(UserAccount u, String title, String msg, String type, Long refId) {
        if (u != null) notificationRepo.save(new VendorNotification(u, title, msg, type, refId));
    }

    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }
    private static String reqStr(Object o, String field) {
        if (o == null || String.valueOf(o).isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " is required.");
        return String.valueOf(o).trim();
    }
    private static String strOr(Object o, String def) { return (o == null || String.valueOf(o).isBlank()) ? def : String.valueOf(o).trim(); }
    private static Long toLong(Object o) { return (o == null || String.valueOf(o).isBlank()) ? null : Long.parseLong(String.valueOf(o).trim()); }
}
