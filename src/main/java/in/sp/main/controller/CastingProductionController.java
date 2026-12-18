package in.sp.main.controller;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import in.sp.main.entity.*;
import in.sp.main.repository.*;
import in.sp.main.service.NotificationService;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Production Scheduling, Location Management, Daily Production Updates, Artist Availability,
 * Project Budget Breakdown Management, and Studio Settings.
 */
@RestController
@RequestMapping("/api/dashboard")
public class CastingProductionController {

    private final ProductionScheduleItemRepository scheduleRepo;
    private final ProductionDailyUpdateRepository dailyUpdateRepo;
    private final ProjectBudgetItemRepository budgetRepo;
    private final ProductionExpenseRepository expenseRepo;
    private final CastingProjectRepository projectRepo;
    private final ArtistProfileRepository artistRepo;
    private final ProjectApplicationRepository appRepo;
    private final CastingCompanyRepository companyRepo;
    private final NotificationService notificationService;
    private final SessionAuthHelper authHelper;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.ProfessionalAvailabilitySyncService availabilitySyncService;

    public CastingProductionController(
            ProductionScheduleItemRepository scheduleRepo,
            ProductionDailyUpdateRepository dailyUpdateRepo,
            ProjectBudgetItemRepository budgetRepo,
            ProductionExpenseRepository expenseRepo,
            CastingProjectRepository projectRepo,
            ArtistProfileRepository artistRepo,
            ProjectApplicationRepository appRepo,
            CastingCompanyRepository companyRepo,
            NotificationService notificationService,
            SessionAuthHelper authHelper,
            ObjectMapper objectMapper
    ) {
        this.scheduleRepo = scheduleRepo;
        this.dailyUpdateRepo = dailyUpdateRepo;
        this.budgetRepo = budgetRepo;
        this.expenseRepo = expenseRepo;
        this.projectRepo = projectRepo;
        this.artistRepo = artistRepo;
        this.appRepo = appRepo;
        this.companyRepo = companyRepo;
        this.notificationService = notificationService;
        this.authHelper = authHelper;
        this.objectMapper = objectMapper;
    }

    // ==================== PRODUCTION SCHEDULING & LOCATIONS ====================

    @GetMapping("/production/schedule")
    @Transactional(readOnly = true)
    public ResponseEntity<?> listSchedule(
            @RequestParam(value = "projectId", required = false) Long projectId,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        List<ProductionScheduleItem> rows = projectId != null
                ? scheduleRepo.findByProjectIdOrderByScheduleDateAscIdDesc(projectId).stream()
                        .filter(s -> company.getId().equals(s.getCompanyId()))
                        .toList()
                : scheduleRepo.findByCompanyIdOrderByScheduleDateAscIdDesc(company.getId());

        List<ProductionDailyUpdate> updates = projectId != null
                ? dailyUpdateRepo.findByProjectIdOrderByUpdateDateDescIdDesc(projectId).stream()
                        .filter(u -> company.getId().equals(u.getCompanyId()))
                        .toList()
                : dailyUpdateRepo.findByCompanyIdOrderByUpdateDateDescIdDesc(company.getId());

        int avgCompletion = rows.isEmpty() ? 0 : (int) Math.round(rows.stream()
                .mapToInt(ProductionScheduleItem::getCompletionPercentage).average().orElse(0));

        return ResponseEntity.ok(Map.of(
                "scheduleItems", rows.stream().map(this::toScheduleMap).toList(),
                "dailyUpdates", updates.stream().map(this::toDailyUpdateMap).toList(),
                "overallCompletion", avgCompletion
        ));
    }

    @PostMapping("/production/schedule")
    @Transactional
    public ResponseEntity<?> createScheduleItem(@RequestBody Map<String, Object> body, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        Long projectId = parseLong(body.get("projectId"));
        if (projectId == null) return ResponseEntity.badRequest().body(Map.of("error", "projectId is required."));
        CastingProject project = projectRepo.findByIdAndCompanyId(projectId, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));

        ProductionScheduleItem item = new ProductionScheduleItem();
        item.setProject(project);
        item.setCompanyId(company.getId());
        item.setScheduleDate(parseDate(body.get("scheduleDate"), LocalDate.now().plusDays(1)));
        item.setCallTime(str(body.get("callTime"), "07:00 AM"));
        item.setWrapTime(str(body.get("wrapTime"), "07:00 PM"));
        item.setLocationName(str(body.get("locationName"), nonBlank(project.getLocation(), "Studio Set")));
        item.setLocationAddress(str(body.get("locationAddress"), ""));
        item.setSceneTitle(str(body.get("sceneTitle"), "Scene Shoot"));
        item.setSceneNotes(str(body.get("sceneNotes"), ""));
        item.setCrewNotes(str(body.get("crewNotes"), ""));
        item.setArtistAvailabilitySummary(str(body.get("artistAvailabilitySummary"), "Confirmed"));
        item.setStatus(str(body.get("status"), "SCHEDULED").toUpperCase(Locale.ROOT));
        item.setCompletionPercentage(parseInt(body.get("completionPercentage"), 0));

        if (body.get("artistIds") instanceof Collection<?> rawIds) {
            List<Long> ids = rawIds.stream().map(this::parseLong).filter(Objects::nonNull).toList();
            if (!ids.isEmpty()) {
                item.setAssignedArtists(artistRepo.findAllById(ids));
            }
        }
        ProductionScheduleItem saved = scheduleRepo.save(item);
        notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                "Production Schedule Added",
                "Added '" + saved.getSceneTitle() + "' on " + saved.getScheduleDate() + " at " + saved.getLocationName() + ".");
        for (ArtistProfile ap : saved.getAssignedArtists()) {
            notificationService.notifyActor(ap,
                    "Shooting Schedule: " + project.getProjectTitle(),
                    company.getCompanyName() + " scheduled you for '" + saved.getSceneTitle() + "' on "
                            + saved.getScheduleDate() + " (" + saved.getCallTime() + ") at " + saved.getLocationName() + ".",
                    "SHOOT_SCHEDULE_ASSIGNED",
                    saved.getId());
            if (availabilitySyncService != null) {
                availabilitySyncService.syncForArtist(ap);
            }
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(toScheduleMap(saved));
    }

    @PatchMapping("/production/schedule/{id}")
    @Transactional
    public ResponseEntity<?> updateScheduleItem(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        ProductionScheduleItem item = scheduleRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Schedule item not found"));
        if (body.containsKey("status")) item.setStatus(str(body.get("status"), item.getStatus()).toUpperCase(Locale.ROOT));
        if (body.containsKey("completionPercentage")) item.setCompletionPercentage(parseInt(body.get("completionPercentage"), item.getCompletionPercentage()));
        if (body.containsKey("locationName")) item.setLocationName(str(body.get("locationName"), item.getLocationName()));
        if (body.containsKey("artistAvailabilitySummary")) item.setArtistAvailabilitySummary(str(body.get("artistAvailabilitySummary"), item.getArtistAvailabilitySummary()));
        if (body.containsKey("crewNotes")) item.setCrewNotes(str(body.get("crewNotes"), item.getCrewNotes()));
        ProductionScheduleItem saved = scheduleRepo.save(item);
        for (ArtistProfile ap : saved.getAssignedArtists()) {
            notificationService.notifyActor(ap,
                    "Shooting Schedule Updated: " + (saved.getProject() != null ? saved.getProject().getProjectTitle() : "Project"),
                    company.getCompanyName() + " updated '" + saved.getSceneTitle() + "' (" + saved.getScheduleDate()
                            + ") — Status: " + saved.getStatus() + " at " + saved.getLocationName() + ".",
                    "SHOOT_SCHEDULE_UPDATED",
                    saved.getId());
            if (availabilitySyncService != null) {
                availabilitySyncService.syncForArtist(ap);
            }
        }
        return ResponseEntity.ok(toScheduleMap(saved));
    }

    @DeleteMapping("/production/schedule/{id}")
    @Transactional
    public ResponseEntity<?> deleteScheduleItem(@PathVariable Long id, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        ProductionScheduleItem item = scheduleRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Schedule item not found"));
        List<Long> affectedArtistIds = item.getAssignedArtists() == null ? List.of()
                : item.getAssignedArtists().stream().map(ArtistProfile::getId).filter(Objects::nonNull).toList();
        scheduleRepo.delete(item);
        scheduleRepo.flush();
        if (availabilitySyncService != null && !affectedArtistIds.isEmpty()) {
            availabilitySyncService.syncForArtistIds(affectedArtistIds);
        }
        return ResponseEntity.ok(Map.of("deleted", true));
    }

    @PostMapping("/production/updates")
    @Transactional
    public ResponseEntity<?> addDailyUpdate(@RequestBody Map<String, Object> body, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        Long projectId = parseLong(body.get("projectId"));
        if (projectId == null) return ResponseEntity.badRequest().body(Map.of("error", "projectId is required."));
        CastingProject project = projectRepo.findByIdAndCompanyId(projectId, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));

        ProductionDailyUpdate u = new ProductionDailyUpdate();
        u.setProject(project);
        u.setCompanyId(company.getId());
        u.setUpdateDate(parseDate(body.get("updateDate"), LocalDate.now()));
        u.setScenesCompleted(str(body.get("scenesCompleted"), ""));
        u.setCrewAttendance(str(body.get("crewAttendance"), "100% present"));
        u.setArtistAvailabilityNotes(str(body.get("artistAvailabilityNotes"), ""));
        u.setCompletionPercent(parseInt(body.get("completionPercent"), 0));
        u.setSummaryNotes(str(body.get("summaryNotes"), ""));
        u.setIssuesOrBlockers(str(body.get("issuesOrBlockers"), ""));
        u.setCreatedBy(company.getRepresentativeName());
        u.setCreatedAt(LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDailyUpdateMap(dailyUpdateRepo.save(u)));
    }

    @GetMapping("/production/availability")
    @Transactional(readOnly = true)
    public ResponseEntity<?> artistAvailability(
            @RequestParam(value = "projectId", required = false) Long projectId,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        boolean activePass = authHelper.hasActivePass(company);
        authHelper.requireCompanyOwner(session);
        List<Long> projIds = projectId != null ? List.of(projectId)
                : projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId()).stream()
                        .map(CastingProject::getId).toList();
        if (projIds.isEmpty()) return ResponseEntity.ok(List.of());
        Map<Long, ArtistProfile> artistMap = new HashMap<>();
        artistRepo.findAll().forEach(a -> artistMap.put(a.getId(), a));
        List<Map<String, Object>> out = appRepo.findByProjectIdInOrderByAppliedAtDesc(projIds).stream()
                .filter(pa -> "SELECTED".equalsIgnoreCase(pa.getStatus()) || "SHORTLISTED".equalsIgnoreCase(pa.getStatus()))
                .map(pa -> {
                    ArtistProfile a = artistMap.get(pa.getArtistId());
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("artistId", pa.getArtistId());
                    m.put("artistName", a != null ? a.getFullName() : "Artist #" + pa.getArtistId());
                    m.put("category", a != null ? a.getCategory() : "");
                    m.put("city", a != null ? a.getCity() : "");
                    m.put("roleName", pa.getRoleName());
                    m.put("applicationStatus", pa.getStatus());
                    m.put("projectId", pa.getProjectId());
                    return activePass ? m : authHelper.redactLockedTalentMap(m);
                }).toList();
        return ResponseEntity.ok(out);
    }

    // ==================== PROJECT BUDGET MANAGEMENT ====================

    @GetMapping("/production/budget")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getBudgetSummary(
            @RequestParam(value = "projectId", required = false) Long projectId,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        List<CastingProject> projects = projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId());
        List<ProjectBudgetItem> items = projectId != null
                ? budgetRepo.findByProjectIdOrderByIdDesc(projectId).stream()
                        .filter(b -> company.getId().equals(b.getCompanyId())).toList()
                : budgetRepo.findByCompanyIdOrderByIdDesc(company.getId());
        List<ProductionExpense> expenses = expenseRepo.findByCompanyIdOrderByExpenseDateDescIdDesc(company.getId()).stream()
                .filter(e -> projectId == null || projectId.equals(e.getProjectId()))
                .toList();

        BigDecimal estimatedTotal = projects.stream()
                .filter(p -> projectId == null || projectId.equals(p.getId()))
                .map(CastingProject::getTotalEstimatedBudget)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal allocatedTotal = items.stream().map(ProjectBudgetItem::getAllocatedAmount)
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal itemSpent = items.stream().map(ProjectBudgetItem::getSpentAmount)
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal expSpent = expenses.stream().map(ProductionExpense::getAmountInr)
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);

        return ResponseEntity.ok(Map.of(
                "items", items.stream().map(this::toBudgetMap).toList(),
                "expenses", expenses,
                "estimatedTotal", estimatedTotal,
                "allocatedTotal", allocatedTotal,
                "spentTotal", itemSpent.add(expSpent),
                "remainingBudget", estimatedTotal.subtract(itemSpent.add(expSpent))
        ));
    }

    @PostMapping("/production/budget")
    @Transactional
    public ResponseEntity<?> addBudgetItem(@RequestBody Map<String, Object> body, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        Long projectId = parseLong(body.get("projectId"));
        if (projectId == null) return ResponseEntity.badRequest().body(Map.of("error", "projectId is required."));
        CastingProject project = projectRepo.findByIdAndCompanyId(projectId, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));

        ProjectBudgetItem item = new ProjectBudgetItem();
        item.setProject(project);
        item.setCompanyId(company.getId());
        item.setCategory(str(body.get("category"), "Production"));
        item.setLineItemTitle(str(body.get("lineItemTitle"), "Line Item"));
        item.setAllocatedAmount(parseDecimal(body.get("allocatedAmount"), BigDecimal.ZERO));
        item.setSpentAmount(parseDecimal(body.get("spentAmount"), BigDecimal.ZERO));
        item.setNotes(str(body.get("notes"), ""));
        item.setUpdatedAt(LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.CREATED).body(toBudgetMap(budgetRepo.save(item)));
    }

    @DeleteMapping("/production/budget/{id}")
    @Transactional
    public ResponseEntity<?> deleteBudgetItem(@PathVariable Long id, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        ProjectBudgetItem item = budgetRepo.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new IllegalArgumentException("Budget item not found"));
        budgetRepo.delete(item);
        return ResponseEntity.ok(Map.of("deleted", true));
    }

    // ==================== STUDIO SETTINGS ====================

    @GetMapping("/settings")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getSettings(HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        Map<String, Object> prefs = parsePrefs(company.getStudioPreferencesJson());
        prefs.putIfAbsent("autoNotifyApplications", true);
        prefs.putIfAbsent("publicStudioProfile", true);
        prefs.putIfAbsent("defaultPaymentTerms", "50% advance, 50% on wrap");
        prefs.putIfAbsent("defaultCurrency", "INR");
        prefs.putIfAbsent("auditionReminderHours", 24);
        return ResponseEntity.ok(Map.of("company", authHelper.toSafeCompanyMap(company), "preferences", prefs));
    }

    @PutMapping("/settings")
    @Transactional
    public ResponseEntity<?> saveSettings(@RequestBody Map<String, Object> body, HttpSession session) {
        CastingCompany company = authHelper.requirePaidDashboardCompany(session);
        authHelper.requireCompanyOwner(session);
        try {
            company.setStudioPreferencesJson(objectMapper.writeValueAsString(body));
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid preferences payload");
        }
        CastingCompany saved = companyRepo.save(company);
        return ResponseEntity.ok(Map.of("message", "Studio settings saved.", "preferences", parsePrefs(saved.getStudioPreferencesJson())));
    }

    // ==================== MAPPERS & HELPERS ====================

    private Map<String, Object> toScheduleMap(ProductionScheduleItem s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("projectId", s.getProject() != null ? s.getProject().getId() : null);
        m.put("projectTitle", s.getProject() != null ? s.getProject().getProjectTitle() : "");
        m.put("scheduleDate", s.getScheduleDate() != null ? s.getScheduleDate().toString() : "");
        m.put("callTime", s.getCallTime());
        m.put("wrapTime", s.getWrapTime());
        m.put("locationName", s.getLocationName());
        m.put("locationAddress", nonBlank(s.getLocationAddress(), ""));
        m.put("sceneTitle", s.getSceneTitle());
        m.put("sceneNotes", nonBlank(s.getSceneNotes(), ""));
        m.put("crewNotes", nonBlank(s.getCrewNotes(), ""));
        m.put("assignedArtists", s.getAssignedArtists() == null ? List.of() : s.getAssignedArtists().stream()
                .map(a -> Map.of("id", a.getId(), "fullName", a.getFullName(), "category", a.getCategory())).toList());
        m.put("artistAvailabilitySummary", nonBlank(s.getArtistAvailabilitySummary(), ""));
        m.put("status", s.getStatus());
        m.put("completionPercentage", s.getCompletionPercentage());
        return m;
    }

    private Map<String, Object> toDailyUpdateMap(ProductionDailyUpdate u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("projectId", u.getProject() != null ? u.getProject().getId() : null);
        m.put("projectTitle", u.getProject() != null ? u.getProject().getProjectTitle() : "");
        m.put("updateDate", u.getUpdateDate() != null ? u.getUpdateDate().toString() : "");
        m.put("scenesCompleted", nonBlank(u.getScenesCompleted(), ""));
        m.put("crewAttendance", nonBlank(u.getCrewAttendance(), ""));
        m.put("artistAvailabilityNotes", nonBlank(u.getArtistAvailabilityNotes(), ""));
        m.put("completionPercent", u.getCompletionPercent());
        m.put("summaryNotes", nonBlank(u.getSummaryNotes(), ""));
        m.put("issuesOrBlockers", nonBlank(u.getIssuesOrBlockers(), ""));
        m.put("createdBy", nonBlank(u.getCreatedBy(), ""));
        return m;
    }

    private Map<String, Object> toBudgetMap(ProjectBudgetItem b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.getId());
        m.put("projectId", b.getProject() != null ? b.getProject().getId() : null);
        m.put("projectTitle", b.getProject() != null ? b.getProject().getProjectTitle() : "");
        m.put("category", b.getCategory());
        m.put("lineItemTitle", b.getLineItemTitle());
        m.put("allocatedAmount", b.getAllocatedAmount());
        m.put("spentAmount", b.getSpentAmount());
        m.put("notes", nonBlank(b.getNotes(), ""));
        return m;
    }

    private Map<String, Object> parsePrefs(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return new LinkedHashMap<>();
        }
    }

    private Long parseLong(Object o) {
        try { return o == null || String.valueOf(o).isBlank() ? null : Long.valueOf(String.valueOf(o).trim()); }
        catch (NumberFormatException ex) { return null; }
    }
    private int parseInt(Object o, int fb) {
        try { return o == null || String.valueOf(o).isBlank() ? fb : Integer.parseInt(String.valueOf(o).trim()); }
        catch (NumberFormatException ex) { return fb; }
    }
    private BigDecimal parseDecimal(Object o, BigDecimal fb) {
        try { return o == null || String.valueOf(o).isBlank() ? fb : new BigDecimal(String.valueOf(o).trim().replace(",", "")); }
        catch (NumberFormatException ex) { return fb; }
    }
    private LocalDate parseDate(Object o, LocalDate fb) {
        try { return o == null || String.valueOf(o).isBlank() ? fb : LocalDate.parse(String.valueOf(o).trim()); }
        catch (Exception ex) { return fb; }
    }
    private String str(Object o, String fb) { return o == null || String.valueOf(o).isBlank() ? fb : String.valueOf(o).trim(); }
    private String nonBlank(String v, String fb) { return v != null && !v.isBlank() ? v : fb; }
}
