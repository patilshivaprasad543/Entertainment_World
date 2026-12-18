package in.sp.main.controller;

import in.sp.main.entity.ActingRequirement;
import in.sp.main.entity.ArtistFolder;
import in.sp.main.entity.ArtistFolderItem;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.entity.ProjectApplication;
import in.sp.main.repository.ActingRequirementRepository;
import in.sp.main.repository.ArtistFolderItemRepository;
import in.sp.main.repository.ArtistFolderRepository;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.repository.ProjectApplicationRepository;
import in.sp.main.service.CastingMediaJsonHelper;
import in.sp.main.service.FileStorageService;
import in.sp.main.service.NotificationService;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Manages multiple Acting Requirements (character roles) per Movie Project.
 * Published requirements automatically reflect in the User / Artist Dashboard.
 */
@RestController
@RequestMapping("/api/dashboard")
public class CastingRequirementsController {

    private static final Set<String> LOCKED_CANDIDATE_STATUSES = Set.of("SELECTED", "OFFER_SENT", "OFFER_ACCEPTED", "CONTRACT_SIGNED", "CONFIRMED");
    private static final Set<String> PRE_LOCK_STATUSES = Set.of(
            "APPLIED", "SUBMITTED", "UNDER_REVIEW", "SHORTLISTED",
            "INVITED", "AUDITION_INVITED", "AUDITION_COMPLETED", "SUGGESTED", "RESCHEDULED"
    );
    private static final Set<String> BOARD_STAGES = Set.of("OPEN", "IN_AUDITION", "LOCKED");

    private final ActingRequirementRepository reqRepo;
    private final CastingProjectRepository projectRepo;
    private final ProjectApplicationRepository appRepo;
    private final ArtistProfileRepository artistRepo;
    private final ArtistFolderItemRepository folderItemRepo;
    private final ArtistFolderRepository folderRepo;
    private final FileStorageService fileStorage;
    private final CastingMediaJsonHelper mediaJsonHelper;
    private final NotificationService notificationService;
    private final SessionAuthHelper authHelper;

    public CastingRequirementsController(
            ActingRequirementRepository reqRepo,
            CastingProjectRepository projectRepo,
            ProjectApplicationRepository appRepo,
            ArtistProfileRepository artistRepo,
            ArtistFolderItemRepository folderItemRepo,
            ArtistFolderRepository folderRepo,
            FileStorageService fileStorage,
            CastingMediaJsonHelper mediaJsonHelper,
            NotificationService notificationService,
            SessionAuthHelper authHelper
    ) {
        this.reqRepo = reqRepo;
        this.projectRepo = projectRepo;
        this.appRepo = appRepo;
        this.artistRepo = artistRepo;
        this.folderItemRepo = folderItemRepo;
        this.folderRepo = folderRepo;
        this.fileStorage = fileStorage;
        this.mediaJsonHelper = mediaJsonHelper;
        this.notificationService = notificationService;
        this.authHelper = authHelper;
    }

    @GetMapping("/requirements")
    @Transactional(readOnly = true)
    public ResponseEntity<?> listAllRequirements(
            @RequestParam(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "status", required = false) String status,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        List<ActingRequirement> rows = projectId != null
                ? reqRepo.findByProjectIdOrderByIdDesc(projectId).stream()
                        .filter(r -> company.getId().equals(r.getCompanyId()))
                        .toList()
                : reqRepo.findByCompanyIdOrderByIdDesc(company.getId());

        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            String st = status.trim();
            rows = rows.stream().filter(r -> st.equalsIgnoreCase(r.getStatus())).toList();
        }
        return ResponseEntity.ok(rows.stream().map(this::toRequirementMap).toList());
    }

    @GetMapping("/projects/{projectId}/requirements")
    @Transactional(readOnly = true)
    public ResponseEntity<?> listByProject(@PathVariable Long projectId, HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        projectRepo.findByIdAndCompanyId(projectId, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        return ResponseEntity.ok(reqRepo.findByProjectIdOrderByIdDesc(projectId).stream()
                .map(this::toRequirementMap)
                .toList());
    }

    @PostMapping(value = "/projects/{projectId}/requirements", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> createRequirementJson(
            @PathVariable Long projectId,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        CastingProject project = projectRepo.findByIdAndCompanyId(projectId, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        ActingRequirement saved = saveRequirementFromFields(company, project, null, body, null);
        return ResponseEntity.status(HttpStatus.CREATED).body(toRequirementMap(saved));
    }

    @PostMapping(value = "/projects/{projectId}/requirements", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> createRequirementMultipart(
            @PathVariable Long projectId,
            @RequestParam Map<String, String> params,
            @RequestParam(value = "referenceFiles", required = false) MultipartFile[] referenceFiles,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        CastingProject project = projectRepo.findByIdAndCompanyId(projectId, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        ActingRequirement saved = saveRequirementFromFields(company, project, null, new LinkedHashMap<>(params), referenceFiles);
        return ResponseEntity.status(HttpStatus.CREATED).body(toRequirementMap(saved));
    }

    @PutMapping("/requirements/{id}")
    public ResponseEntity<?> updateRequirement(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        ActingRequirement existing = reqRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Acting requirement not found"));
        ActingRequirement saved = saveRequirementFromFields(company, existing.getProject(), existing, body, null);
        return ResponseEntity.ok(toRequirementMap(saved));
    }

    @PostMapping(value = "/requirements/{id}/materials", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadMaterials(
            @PathVariable Long id,
            @RequestParam("files") MultipartFile[] files,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        ActingRequirement existing = reqRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Acting requirement not found"));
        List<String> current = new ArrayList<>(mediaJsonHelper.parsePhotos(existing.getReferenceMaterialPathsJson()));
        if (files != null) {
            for (MultipartFile f : files) {
                if (f != null && !f.isEmpty()) {
                    current.add(fileStorage.store(f, "projects"));
                }
            }
        }
        existing.setReferenceMaterialPathsJson(mediaJsonHelper.toPhotosJson(current));
        existing.setUpdatedAt(LocalDateTime.now());
        return ResponseEntity.ok(toRequirementMap(reqRepo.save(existing)));
    }

    @PatchMapping("/requirements/{id}/status")
    public ResponseEntity<?> updateStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        ActingRequirement existing = reqRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Acting requirement not found"));
        String next = body.getOrDefault("status", "PUBLISHED").trim().toUpperCase(Locale.ROOT);
        if (!Set.of("DRAFT", "PUBLISHED", "CLOSED").contains(next)) {
            return ResponseEntity.badRequest().body(Map.of("error", "Status must be DRAFT, PUBLISHED, or CLOSED."));
        }
        existing.setStatus(next);
        existing.setUpdatedAt(LocalDateTime.now());
        return ResponseEntity.ok(toRequirementMap(reqRepo.save(existing)));
    }

    @DeleteMapping("/requirements/{id}")
    @Transactional
    public ResponseEntity<?> deleteRequirement(@PathVariable Long id, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        ActingRequirement existing = reqRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Acting requirement not found"));
        if (existing.getProject() != null) {
            List<ProjectApplication> linked = appRepo.findByProjectIdOrderByAppliedAtDesc(existing.getProject().getId());
            for (ProjectApplication app : linked) {
                if (id.equals(app.getActingRequirementId())) {
                    app.setActingRequirementId(null);
                    appRepo.save(app);
                }
            }
        }
        reqRepo.delete(existing);
        return ResponseEntity.ok(Map.of("deleted", true));
    }

    @PatchMapping("/requirements/{id}/board-stage")
    @Transactional
    public ResponseEntity<?> updateBoardStage(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        ActingRequirement existing = reqRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Acting requirement not found"));
        if (existing.getProject() != null) {
            authHelper.requireProjectAccess(session, existing.getProject().getId());
        }
        String stage = body.getOrDefault("boardStage", "OPEN").trim().toUpperCase(Locale.ROOT);
        if (!BOARD_STAGES.contains(stage)) {
            return ResponseEntity.badRequest().body(Map.of("error", "boardStage must be OPEN, IN_AUDITION, or LOCKED."));
        }
        existing.setBoardStage(stage);
        existing.setUpdatedAt(LocalDateTime.now());
        reqRepo.save(existing);
        return ResponseEntity.ok(Map.of("id", existing.getId(), "boardStage", existing.getBoardStage()));
    }

    @GetMapping("/projects/{projectId}/cast-board")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getProjectCastBoard(@PathVariable Long projectId, HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        authHelper.requireProjectAccess(session, projectId);
        CastingProject project = projectRepo.findByIdAndCompanyId(projectId, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));

        List<ActingRequirement> roles = reqRepo.findByProjectIdOrderByIdDesc(projectId);
        List<ProjectApplication> apps = appRepo.findByProjectIdOrderByAppliedAtDesc(projectId);
        Map<Long, ArtistProfile> artistMap = new LinkedHashMap<>();
        artistRepo.findAll().forEach(a -> artistMap.put(a.getId(), a));

        Map<Long, ArtistFolder> folderMap = new LinkedHashMap<>();
        folderRepo.findByCompanyIdOrderByIdAsc(company.getId()).forEach(f -> folderMap.put(f.getId(), f));
        Map<Long, List<String>> artistFolders = new LinkedHashMap<>();
        for (ArtistFolderItem fi : folderItemRepo.findByCompanyIdOrderBySavedAtDesc(company.getId())) {
            ArtistFolder f = folderMap.get(fi.getFolderId());
            if (f != null) {
                artistFolders.computeIfAbsent(fi.getArtistId(), k -> new ArrayList<>()).add(f.getFolderName());
            }
        }

        Set<Long> lockedArtistIds = new LinkedHashSet<>();
        for (ProjectApplication app : apps) {
            if (LOCKED_CANDIDATE_STATUSES.contains(nonBlank(app.getStatus(), "").toUpperCase(Locale.ROOT))) {
                lockedArtistIds.add(app.getArtistId());
            }
        }

        Map<Long, List<Map<String, Object>>> assignedByRole = new LinkedHashMap<>();
        List<Map<String, Object>> unassignedApps = new ArrayList<>();
        List<Map<String, Object>> rejectedPool = new ArrayList<>();
        Set<Long> artistsInProject = new LinkedHashSet<>();

        for (ProjectApplication app : apps) {
            ArtistProfile artist = artistMap.get(app.getArtistId());
            if (artist == null) continue;
            artistsInProject.add(artist.getId());
            Map<String, Object> cand = toBoardCandidate(app, artist, artistFolders.getOrDefault(artist.getId(), List.of()));
            cand.put("lockedInProject", lockedArtistIds.contains(artist.getId()));
            if ("REJECTED".equalsIgnoreCase(nonBlank(app.getStatus(), ""))) {
                cand.put("source", "REJECTED");
                rejectedPool.add(cand);
            } else if (app.getActingRequirementId() != null) {
                assignedByRole.computeIfAbsent(app.getActingRequirementId(), k -> new ArrayList<>()).add(cand);
            } else if (!lockedArtistIds.contains(artist.getId())) {
                unassignedApps.add(cand);
            }
        }

        List<Map<String, Object>> roleCards = new ArrayList<>();
        int openCount = 0;
        int auditionCount = 0;
        int lockedCount = 0;
        int totalSlotsRequired = 0;
        int totalSlotsCast = 0;

        for (ActingRequirement r : roles) {
            Map<String, Object> card = toRequirementMap(r);
            List<Map<String, Object>> assigned = assignedByRole.getOrDefault(r.getId(), List.of());
            int roleCastCount = (int) assigned.stream()
                    .filter(c -> LOCKED_CANDIDATE_STATUSES.contains(String.valueOf(c.get("status")).toUpperCase(Locale.ROOT)))
                    .count();
            int roleAuditionCount = assigned.size() - roleCastCount;
            String stage = normalizeStage(r.getBoardStage());
            if ("OPEN".equals(stage)) openCount++;
            else if ("IN_AUDITION".equals(stage)) auditionCount++;
            else lockedCount++;

            totalSlotsRequired += Math.max(1, r.getArtistsRequiredCount());
            totalSlotsCast += roleCastCount;

            card.put("boardStage", stage);
            card.put("assignedCandidates", assigned);
            card.put("castCount", roleCastCount);
            card.put("auditionCount", roleAuditionCount);
            roleCards.add(card);
        }

        List<Map<String, Object>> talentPool = new ArrayList<>(unassignedApps);
        for (Map.Entry<Long, List<String>> entry : artistFolders.entrySet()) {
            if (artistsInProject.contains(entry.getKey())) continue;
            ArtistProfile a = artistMap.get(entry.getKey());
            if (a != null) {
                talentPool.add(toPoolArtist(a, "SAVED", entry.getValue()));
            }
        }
        for (ArtistProfile a : artistMap.values()) {
            if (artistsInProject.contains(a.getId()) || artistFolders.containsKey(a.getId())) continue;
            talentPool.add(toPoolArtist(a, "DIRECTORY", List.of()));
        }

        Map<String, Object> projSummary = new LinkedHashMap<>();
        projSummary.put("id", project.getId());
        projSummary.put("projectTitle", project.getProjectTitle());
        projSummary.put("projectType", project.getProjectType());
        projSummary.put("projectStage", project.getProjectStage());
        projSummary.put("status", project.getStatus());
        projSummary.put("budget", project.getBudget());
        projSummary.put("projectLanguage", project.getProjectLanguage());
        projSummary.put("location", project.getLocation());

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalRoles", roleCards.size());
        summary.put("openRoles", openCount);
        summary.put("inAuditionRoles", auditionCount);
        summary.put("lockedRoles", lockedCount);
        summary.put("totalSlotsRequired", totalSlotsRequired);
        summary.put("totalSlotsCast", totalSlotsCast);
        summary.put("poolCount", talentPool.size());
        summary.put("rejectedCount", rejectedPool.size());

        if (!activePass) {
            roleCards.forEach(card -> {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> candList = (List<Map<String, Object>>) card.get("assignedCandidates");
                if (candList != null) candList.forEach(authHelper::redactLockedTalentMap);
            });
            talentPool.forEach(authHelper::redactLockedTalentMap);
            rejectedPool.forEach(authHelper::redactLockedTalentMap);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("hasActivePass", activePass);
        out.put("project", projSummary);
        out.put("roles", roleCards);
        out.put("talentPool", talentPool);
        out.put("rejectedPool", rejectedPool);
        out.put("summary", summary);
        return ResponseEntity.ok(out);
    }

    @PostMapping("/projects/{projectId}/cast-board/assign")
    @Transactional
    public ResponseEntity<?> assignToCastRole(
            @PathVariable Long projectId,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireProjectAccess(session, projectId);
        CastingProject project = projectRepo.findByIdAndCompanyId(projectId, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));

        Long applicationId = longOrNull(body.get("applicationId"));
        Long artistId = longOrNull(body.get("artistId"));
        Long targetRoleId = longOrNull(body.get("actingRequirementId"));
        String slotStatusRaw = str(body.get("slotStatus")).toUpperCase(Locale.ROOT);
        String slotStatus = slotStatusRaw.isBlank() ? null : slotStatusRaw;
        boolean allowUnlock = Boolean.parseBoolean(String.valueOf(body.getOrDefault("allowUnlock", false)));

        ActingRequirement targetRole = null;
        if (targetRoleId != null) {
            targetRole = reqRepo.findByIdAndCompanyId(targetRoleId, company.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Target character role not found"));
            if (targetRole.getProject() == null || !projectId.equals(targetRole.getProject().getId())) {
                throw new IllegalArgumentException("Role does not belong to the selected project.");
            }
        }

        ProjectApplication app = null;
        if (applicationId != null) {
            app = appRepo.findById(applicationId)
                    .orElseThrow(() -> new IllegalArgumentException("Application not found"));
            if (!projectId.equals(app.getProjectId())) {
                throw new IllegalArgumentException("Application belongs to a different project.");
            }
        } else if (artistId != null) {
            ArtistProfile artist = artistRepo.findById(artistId)
                    .orElseThrow(() -> new IllegalArgumentException("Artist profile not found"));
            if (targetRoleId != null) {
                app = appRepo.findByActingRequirementIdAndArtistId(targetRoleId, artist.getId()).orElse(null);
            }
            if (app == null) {
                // Only reuse an unassigned application in this project; never hijack another role's row
                app = appRepo.findByProjectIdOrderByAppliedAtDesc(projectId).stream()
                        .filter(a -> artist.getId().equals(a.getArtistId()) && a.getActingRequirementId() == null)
                        .findFirst()
                        .orElse(null);
            }
            if (app == null) {
                app = new ProjectApplication();
                app.setProjectId(projectId);
                app.setArtistId(artist.getId());
                app.setStatus(slotStatus != null ? slotStatus : "SHORTLISTED");
                app.setAppliedAt(LocalDateTime.now());
            }
        } else {
            return ResponseEntity.badRequest().body(Map.of("error", "applicationId or artistId is required."));
        }

        boolean trulyNew = (app.getId() == null);
        String previousStatus = trulyNew ? null : app.getStatus();
        String previousStatusUpper = nonBlank(previousStatus, "").toUpperCase(Locale.ROOT);
        boolean wasLocked = !trulyNew && LOCKED_CANDIDATE_STATUSES.contains(previousStatusUpper);
        boolean isDowngradeStatus = slotStatus != null && PRE_LOCK_STATUSES.contains(slotStatus);
        if (targetRole != null && wasLocked && isDowngradeStatus && !allowUnlock) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "error", "This candidate is already Cast / Locked. Use Unlock before moving back to Shortlisted or In Audition."
            ));
        }

        Long previousRoleId = app.getActingRequirementId();
        if (targetRole != null) {
            app.setActingRequirementId(targetRole.getId());
            app.setRoleName(targetRole.getCharacterName());
            app.setAssignedRole(targetRole.getCharacterName());
            if (slotStatus != null) {
                app.setStatus(slotStatus);
            } else if ("APPLIED".equalsIgnoreCase(app.getStatus())
                    || "UNDER_REVIEW".equalsIgnoreCase(app.getStatus())
                    || "REJECTED".equalsIgnoreCase(app.getStatus())) {
                app.setStatus("SHORTLISTED");
            }
        } else {
            app.setActingRequirementId(null);
            app.setAssignedRole(null);
            app.setRoleName(nonBlank(project.getCharacterName(), project.getTargetCategory()));
            if (slotStatus != null) {
                app.setStatus(slotStatus);
            }
        }

        if (body.containsKey("backupCandidate")) {
            app.setBackupCandidate(Boolean.parseBoolean(String.valueOf(body.get("backupCandidate"))));
        }
        if (body.containsKey("rating") && !str(body.get("rating")).isBlank()) {
            int r = Integer.parseInt(str(body.get("rating")));
            app.setRating(Math.max(1, Math.min(5, r)));
        }
        if (body.containsKey("internalComment")) {
            app.setInternalComment(str(body.get("internalComment")));
        }
        app.setUpdatedAt(LocalDateTime.now());
        ProjectApplication savedApp = appRepo.save(app);

        // Sync affected role boardStages cleanly
        if (previousRoleId != null && !previousRoleId.equals(targetRoleId)) {
            reqRepo.findByIdAndCompanyId(previousRoleId, company.getId()).ifPresent(prev -> syncRoleStageFromApps(prev, projectId));
        }
        String effectiveStage = "OPEN";
        if (targetRole != null) {
            effectiveStage = syncRoleStageFromApps(targetRole, projectId);
        }

        boolean roleChanged = (targetRole != null && !targetRole.getId().equals(previousRoleId));
        boolean statusChanged = savedApp.getStatus() != null && !savedApp.getStatus().equalsIgnoreCase(previousStatus);
        boolean notified = false;
        if (trulyNew || roleChanged || statusChanged || slotStatus != null) {
            notified = notifyCandidateStageChange(company, project, targetRole, savedApp);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("ok", true);
        resp.put("applicationId", savedApp.getId());
        resp.put("artistId", savedApp.getArtistId());
        resp.put("actingRequirementId", savedApp.getActingRequirementId());
        resp.put("slotStatus", savedApp.getStatus());
        resp.put("boardStage", effectiveStage);
        resp.put("notified", notified);
        return ResponseEntity.ok(resp);
    }

    private ActingRequirement saveRequirementFromFields(
            CastingCompany company,
            CastingProject project,
            ActingRequirement target,
            Map<String, Object> body,
            MultipartFile[] referenceFiles
    ) {
        ActingRequirement req = target != null ? target : new ActingRequirement();
        String charName = str(body.get("characterName"));
        if (target == null && charName.isBlank()) {
            throw new IllegalArgumentException("Character / role name is required.");
        }
        if (!charName.isBlank()) req.setCharacterName(charName);
        if (body.containsKey("roleTitle") || target == null) {
            String rt = str(body.get("roleTitle"));
            req.setRoleTitle(rt.isBlank() ? req.getCharacterName() : rt);
        }
        if (body.containsKey("actorType")) {
            req.setActorType(str(body.get("actorType")));
        }
        if (body.containsKey("genderPreference") || target == null) {
            req.setGenderPreference(nonBlank(str(body.get("genderPreference")), "Any"));
        }
        if (body.containsKey("ageMin") && !str(body.get("ageMin")).isBlank()) {
            req.setAgeMin(Integer.parseInt(str(body.get("ageMin"))));
        }
        if (body.containsKey("ageMax") && !str(body.get("ageMax")).isBlank()) {
            req.setAgeMax(Integer.parseInt(str(body.get("ageMax"))));
        }
        if (req.getAgeMax() < req.getAgeMin()) {
            req.setAgeMax(req.getAgeMin());
        }
        if (body.containsKey("language") || target == null) {
            req.setLanguage(nonBlank(str(body.get("language")), nonBlank(project.getProjectLanguage(), "Hindi")));
        }
        if (body.containsKey("actingExperience") || target == null) {
            req.setActingExperience(nonBlank(str(body.get("actingExperience")), "Any"));
        }
        if (body.containsKey("requiredSkills")) req.setRequiredSkills(str(body.get("requiredSkills")));
        if (body.containsKey("location") || target == null) {
            req.setLocation(nonBlank(str(body.get("location")), nonBlank(project.getLocation(), company.getCity())));
        }
        if (body.containsKey("remuneration")) {
            String remStr = str(body.get("remuneration")).replace(",", "");
            req.setRemuneration(remStr.isBlank() ? null : new BigDecimal(remStr));
        }
        if (body.containsKey("remunerationMax")) {
            String maxStr = str(body.get("remunerationMax")).replace(",", "");
            req.setRemunerationMax(maxStr.isBlank() ? null : new BigDecimal(maxStr));
        }
        if (body.containsKey("remunerationBasis") || target == null) {
            req.setRemunerationBasis(nonBlank(str(body.get("remunerationBasis")), "Per project"));
        }
        if (body.containsKey("artistsRequiredCount") && !str(body.get("artistsRequiredCount")).isBlank()) {
            req.setArtistsRequiredCount(Math.max(1, Integer.parseInt(str(body.get("artistsRequiredCount")))));
        }
        if (body.containsKey("applicationDeadline") && !str(body.get("applicationDeadline")).isBlank()) {
            req.setApplicationDeadline(LocalDate.parse(str(body.get("applicationDeadline"))));
        }
        if (body.containsKey("description")) req.setDescription(str(body.get("description")));
        if (body.containsKey("boardStage")) {
            String bs = str(body.get("boardStage")).toUpperCase(Locale.ROOT);
            if (BOARD_STAGES.contains(bs)) req.setBoardStage(bs);
        } else if (target == null) {
            req.setBoardStage("OPEN");
        }
        if (body.containsKey("status")) {
            String st = str(body.get("status")).toUpperCase(Locale.ROOT);
            if (Set.of("DRAFT", "PUBLISHED", "CLOSED").contains(st)) req.setStatus(st);
        } else if (target == null) {
            req.setStatus("PUBLISHED");
        }

        if (referenceFiles != null && referenceFiles.length > 0) {
            List<String> paths = new ArrayList<>(mediaJsonHelper.parsePhotos(req.getReferenceMaterialPathsJson()));
            for (MultipartFile f : referenceFiles) {
                if (f != null && !f.isEmpty()) paths.add(fileStorage.store(f, "projects"));
            }
            req.setReferenceMaterialPathsJson(mediaJsonHelper.toPhotosJson(paths));
        }

        req.setProject(project);
        req.setCompanyId(company.getId());
        if (req.getCreatedAt() == null) req.setCreatedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());

        ActingRequirement saved = reqRepo.save(req);
        if (target == null && "PUBLISHED".equalsIgnoreCase(saved.getStatus())) {
            notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                    "Acting Requirement Published",
                    "Role '" + saved.getCharacterName() + "' for '" + project.getProjectTitle() + "' is now live on the Artist Dashboard.");
        }
        return saved;
    }

    private Map<String, Object> toRequirementMap(ActingRequirement r) {
        CastingProject p = r.getProject();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("projectId", p != null ? p.getId() : null);
        m.put("projectTitle", p != null ? p.getProjectTitle() : "");
        m.put("companyId", r.getCompanyId());
        m.put("characterName", r.getCharacterName());
        m.put("roleTitle", nonBlank(r.getRoleTitle(), r.getCharacterName()));
        m.put("actorType", nonBlank(r.getActorType(), ""));
        m.put("genderPreference", r.getGenderPreference());
        m.put("ageMin", r.getAgeMin());
        m.put("ageMax", r.getAgeMax());
        m.put("language", r.getLanguage());
        m.put("actingExperience", r.getActingExperience());
        m.put("requiredSkills", nonBlank(r.getRequiredSkills(), ""));
        m.put("location", nonBlank(r.getLocation(), ""));
        m.put("remuneration", r.getRemuneration());
        m.put("remunerationMax", r.getRemunerationMax());
        m.put("remunerationBasis", r.getRemunerationBasis());
        m.put("artistsRequiredCount", r.getArtistsRequiredCount());
        m.put("applicationDeadline", r.getApplicationDeadline() != null ? r.getApplicationDeadline().toString() : "");
        m.put("referenceMaterials", mediaJsonHelper.parsePhotos(r.getReferenceMaterialPathsJson()));
        m.put("description", nonBlank(r.getDescription(), ""));
        m.put("status", r.getStatus());
        m.put("boardStage", normalizeStage(r.getBoardStage()));
        m.put("applicationsCount", appRepo.countByActingRequirementId(r.getId()));
        m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : "");
        return m;
    }

    private String syncRoleStageFromApps(ActingRequirement role, Long projectId) {
        List<ProjectApplication> roleApps = appRepo.findByProjectIdOrderByAppliedAtDesc(projectId).stream()
                .filter(a -> role.getId().equals(a.getActingRequirementId()))
                .filter(a -> !"REJECTED".equalsIgnoreCase(nonBlank(a.getStatus(), "")))
                .toList();
        long castCount = roleApps.stream()
                .filter(a -> LOCKED_CANDIDATE_STATUSES.contains(nonBlank(a.getStatus(), "").toUpperCase(Locale.ROOT)))
                .count();
        String current = normalizeStage(role.getBoardStage());
        String next;
        if (castCount >= Math.max(1, role.getArtistsRequiredCount())) {
            next = "LOCKED";
        } else if (!roleApps.isEmpty()) {
            next = "IN_AUDITION";
        } else {
            next = "OPEN";
        }
        if (!next.equals(current)) {
            role.setBoardStage(next);
            role.setUpdatedAt(LocalDateTime.now());
            reqRepo.save(role);
        }
        return next;
    }

    private boolean notifyCandidateStageChange(
            CastingCompany company,
            CastingProject project,
            ActingRequirement role,
            ProjectApplication app
    ) {
        ArtistProfile artist = artistRepo.findById(app.getArtistId()).orElse(null);
        if (artist == null) return false;

        String st = nonBlank(app.getStatus(), "").toUpperCase(Locale.ROOT);
        String roleLabel = role != null ? role.getCharacterName() : nonBlank(app.getAssignedRole(), app.getRoleName());
        if (role != null && LOCKED_CANDIDATE_STATUSES.contains(st)) {
            notificationService.notifyActor(
                    artist,
                    "Cast Locked: " + project.getProjectTitle(),
                    company.getCompanyName() + " locked you for the character role '" + roleLabel + "' in '" + project.getProjectTitle() + "'.",
                    "CASTING_ROLE_LOCKED",
                    app.getId()
            );
            notificationService.notifyCompany(
                    company.getId(),
                    company.getCompanyEmail(),
                    "Actor Locked: " + roleLabel,
                    artist.getFullName() + " has been locked for '" + roleLabel + "' in '" + project.getProjectTitle() + "'."
            );
            return true;
        }
        if (role != null && ("INVITED".equals(st) || "AUDITION_INVITED".equals(st))) {
            notificationService.notifyActor(
                    artist,
                    "In Audition: " + project.getProjectTitle(),
                    company.getCompanyName() + " moved you to In Audition for '" + roleLabel + "' in '" + project.getProjectTitle() + "'.",
                    "CASTING_APP_INVITED",
                    app.getId()
            );
            return true;
        }
        if (role != null && "SHORTLISTED".equals(st)) {
            notificationService.notifyActor(
                    artist,
                    "Shortlisted for Role: " + project.getProjectTitle(),
                    company.getCompanyName() + " shortlisted you for '" + roleLabel + "' in '" + project.getProjectTitle() + "'.",
                    "CASTING_APP_SHORTLISTED",
                    app.getId()
            );
            return true;
        }
        if ("REJECTED".equals(st)) {
            notificationService.notifyActor(
                    artist,
                    "Application Update: " + project.getProjectTitle(),
                    company.getCompanyName() + " updated your casting status for '" + project.getProjectTitle() + "'.",
                    "CASTING_APP_REJECTED",
                    app.getId()
            );
            return true;
        }
        return false;
    }

    private static String normalizeStage(String raw) {
        if (raw == null || raw.isBlank()) return "OPEN";
        String s = raw.trim().toUpperCase(Locale.ROOT);
        return BOARD_STAGES.contains(s) ? s : "OPEN";
    }

    private static Map<String, Object> toBoardCandidate(ProjectApplication app, ArtistProfile artist, List<String> folders) {
        Map<String, Object> m = toPoolArtist(artist, app.getStatus(), folders);
        m.put("applicationId", app.getId());
        m.put("actingRequirementId", app.getActingRequirementId());
        m.put("roleName", app.getRoleName());
        m.put("assignedRole", app.getAssignedRole());
        m.put("rating", app.getRating());
        m.put("internalComment", app.getInternalComment());
        m.put("backupCandidate", app.isBackupCandidate());
        m.put("source", "PROJECT_APP");
        return m;
    }

    private static Map<String, Object> toPoolArtist(ArtistProfile a, String status, List<String> folders) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("applicationId", null);
        m.put("artistId", a.getId());
        m.put("fullName", a.getFullName());
        m.put("category", nonBlank(a.getCategory(), "Actor"));
        m.put("secondaryRoles", nonBlank(a.getSecondaryRoles(), ""));
        m.put("gender", nonBlank(a.getGender(), "Any"));
        m.put("age", a.getAge());
        m.put("city", nonBlank(a.getCity(), "India"));
        m.put("expertise", nonBlank(a.getExpertise(), ""));
        m.put("avatarUrl", nonBlank(a.getAvatarUrl(), "/images/default-avatar.png"));
        m.put("status", status);
        m.put("folderNames", folders);
        m.put("actingRequirementId", null);
        m.put("source", folders != null && !folders.isEmpty() ? "SAVED" : "DIRECTORY");
        return m;
    }

    private static Long longOrNull(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return null;
        return Long.valueOf(s);
    }

    private static String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    private static String nonBlank(String v, String fb) { return (v != null && !v.isBlank()) ? v : fb; }
}
