package com.example.demo.controller;

import com.example.demo.model.CastingCallPost;
import com.example.demo.model.FaceRequest;
import com.example.demo.model.ProductionHouse;
import com.example.demo.model.PromotionCampaign;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.repository.CastingCallApplicationRepository;
import com.example.demo.repository.CastingCallPostRepository;
import com.example.demo.repository.CastingPostRepository;
import com.example.demo.repository.FaceRequestRepository;
import com.example.demo.repository.ProductionHouseRepository;
import com.example.demo.repository.PromotionCampaignRepository;
import com.example.demo.service.ProductionHouseVerificationService;
import com.example.demo.service.SessionAuthService;
import in.sp.main.entity.ActingRequirement;
import in.sp.main.entity.CastingProject;
import in.sp.main.entity.ProductionScheduleItem;
import in.sp.main.entity.ProjectBudgetItem;
import in.sp.main.repository.ActingRequirementRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.repository.ProductionScheduleItemRepository;
import in.sp.main.repository.ProjectBudgetItemRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Production House-scoped endpoints for the 6 sub-modules moved from the Casting Company dashboard:
 * Production Schedule, Project Budget Management, Movie Promotions / Influencers,
 * Cast Board (Roles), Movies & Reels, and Casting Posts.
 *
 * Every query is strictly scoped to the logged-in ProductionHouse ID.
 */
@RestController
@RequestMapping("/api/production-house/tools")
public class ProductionHouseMovedModulesController {

    private final SessionAuthService sessionAuthService;
    private final ProductionHouseVerificationService phService;
    private final ProductionHouseRepository phRepo;
    private final CastingProjectRepository projectRepo;
    private final ProductionScheduleItemRepository scheduleRepo;
    private final ProjectBudgetItemRepository budgetRepo;
    private final ActingRequirementRepository reqRepo;
    private final PromotionCampaignRepository promoRepo;
    private final CastingPostRepository castingPostRepo;
    private final CastingCallPostRepository castingCallRepo;
    private final CastingCallApplicationRepository callAppRepo;
    private final FaceRequestRepository faceRequestRepo;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.UserDashboardFlowService userDashboardFlowService;

    public ProductionHouseMovedModulesController(
            SessionAuthService sessionAuthService,
            ProductionHouseVerificationService phService,
            ProductionHouseRepository phRepo,
            CastingProjectRepository projectRepo,
            ProductionScheduleItemRepository scheduleRepo,
            ProjectBudgetItemRepository budgetRepo,
            ActingRequirementRepository reqRepo,
            PromotionCampaignRepository promoRepo,
            CastingPostRepository castingPostRepo,
            CastingCallPostRepository castingCallRepo,
            CastingCallApplicationRepository callAppRepo,
            FaceRequestRepository faceRequestRepo,
            ObjectMapper objectMapper
    ) {
        this.sessionAuthService = sessionAuthService;
        this.phService = phService;
        this.phRepo = phRepo;
        this.projectRepo = projectRepo;
        this.scheduleRepo = scheduleRepo;
        this.budgetRepo = budgetRepo;
        this.reqRepo = reqRepo;
        this.promoRepo = promoRepo;
        this.castingPostRepo = castingPostRepo;
        this.castingCallRepo = castingCallRepo;
        this.callAppRepo = callAppRepo;
        this.faceRequestRepo = faceRequestRepo;
        this.objectMapper = objectMapper;
    }

    private ProductionHouse requirePc(HttpServletRequest req) {
        UserAccount user = sessionAuthService.requireUser(req, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        return phService.requireForUser(user);
    }

    private List<CastingProject> myProjects(ProductionHouse ph) {
        return projectRepo.findAll().stream()
                .filter(p -> ph.getId().equals(p.getProductionHouseId()))
                .sorted(Comparator.comparing(CastingProject::getId).reversed())
                .toList();
    }

    private CastingProject requireMyProject(ProductionHouse ph, Long projectId) {
        return myProjects(ph).stream()
                .filter(p -> p.getId().equals(projectId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Project does not belong to your Production Company."));
    }

    // ==================== 1. PRODUCTION SCHEDULE ====================
    @GetMapping("/schedule")
    @Transactional(readOnly = true)
    public Map<String, Object> listSchedule(HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        List<CastingProject> projs = myProjects(ph);
        Set<Long> projIds = new HashSet<>(projs.stream().map(CastingProject::getId).toList());
        List<Map<String, Object>> items = scheduleRepo.findAll().stream()
                .filter(s -> ph.getId().equals(s.getProductionHouseId())
                        || (s.getProject() != null && projIds.contains(s.getProject().getId())))
                .sorted(Comparator.comparing(ProductionScheduleItem::getScheduleDate, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(s -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", s.getId());
                    m.put("projectId", s.getProject() != null ? s.getProject().getId() : null);
                    m.put("projectTitle", s.getProject() != null ? s.getProject().getProjectTitle() : "—");
                    m.put("scheduleDate", s.getScheduleDate() != null ? s.getScheduleDate().toString() : null);
                    m.put("callTime", s.getCallTime());
                    m.put("wrapTime", s.getWrapTime());
                    m.put("locationName", s.getLocationName());
                    m.put("sceneTitle", s.getSceneTitle());
                    m.put("status", s.getStatus());
                    return m;
                }).toList();
        return Map.of("projects", projs.stream().map(this::projMini).toList(), "items", items);
    }

    @PostMapping("/schedule")
    @Transactional
    public ResponseEntity<Map<String, Object>> createSchedule(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        Long projectId = parseLong(body.get("projectId"));
        CastingProject proj = requireMyProject(ph, projectId);
        ProductionScheduleItem item = new ProductionScheduleItem();
        item.setProject(proj);
        item.setCompanyId(proj.getCompanyId() != null ? proj.getCompanyId() : 0L);
        item.setProductionHouseId(ph.getId());
        item.setScheduleDate(parseDate(body.get("scheduleDate"), LocalDate.now().plusDays(7)));
        item.setCallTime(str(body.get("callTime"), "07:00 AM"));
        item.setWrapTime(str(body.get("wrapTime"), "07:00 PM"));
        item.setLocationName(str(body.get("locationName"), proj.getLocation() != null ? proj.getLocation() : "TBD"));
        item.setSceneTitle(str(body.get("sceneTitle"), "Shoot Day"));
        item.setStatus(str(body.get("status"), "SCHEDULED"));
        item = scheduleRepo.save(item);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", item.getId(), "status", item.getStatus()));
    }

    @DeleteMapping("/schedule/{id}")
    @Transactional
    public Map<String, Object> deleteSchedule(@PathVariable Long id, HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        ProductionScheduleItem item = scheduleRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schedule item not found."));
        boolean owns = ph.getId().equals(item.getProductionHouseId())
                || (item.getProject() != null && ph.getId().equals(item.getProject().getProductionHouseId()));
        if (!owns) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        scheduleRepo.delete(item);
        return Map.of("deleted", true);
    }

    // ==================== 2. PROJECT BUDGET MANAGEMENT ====================
    @GetMapping("/budget")
    @Transactional(readOnly = true)
    public Map<String, Object> listBudget(HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        List<CastingProject> projs = myProjects(ph);
        Set<Long> projIds = new HashSet<>(projs.stream().map(CastingProject::getId).toList());
        List<Map<String, Object>> items = budgetRepo.findAll().stream()
                .filter(b -> ph.getId().equals(b.getProductionHouseId())
                        || (b.getProject() != null && projIds.contains(b.getProject().getId())))
                .map(b -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", b.getId());
                    m.put("projectId", b.getProject() != null ? b.getProject().getId() : null);
                    m.put("projectTitle", b.getProject() != null ? b.getProject().getProjectTitle() : "—");
                    m.put("category", b.getCategory());
                    m.put("lineItemTitle", b.getLineItemTitle());
                    m.put("allocatedAmount", b.getAllocatedAmount());
                    m.put("spentAmount", b.getSpentAmount());
                    return m;
                }).toList();
        return Map.of("projects", projs.stream().map(this::projMini).toList(), "items", items);
    }

    @PostMapping("/budget")
    @Transactional
    public ResponseEntity<Map<String, Object>> createBudget(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        CastingProject proj = requireMyProject(ph, parseLong(body.get("projectId")));
        ProjectBudgetItem item = new ProjectBudgetItem();
        item.setProject(proj);
        item.setCompanyId(proj.getCompanyId() != null ? proj.getCompanyId() : 0L);
        item.setProductionHouseId(ph.getId());
        item.setCategory(str(body.get("category"), "Cast"));
        item.setLineItemTitle(str(body.get("lineItemTitle"), "Budget Line"));
        item.setAllocatedAmount(parseDecimal(body.get("allocatedAmount")));
        item.setSpentAmount(parseDecimal(body.get("spentAmount")));
        item = budgetRepo.save(item);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", item.getId()));
    }

    @DeleteMapping("/budget/{id}")
    @Transactional
    public Map<String, Object> deleteBudget(@PathVariable Long id, HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        ProjectBudgetItem item = budgetRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Budget item not found."));
        boolean owns = ph.getId().equals(item.getProductionHouseId())
                || (item.getProject() != null && ph.getId().equals(item.getProject().getProductionHouseId()));
        if (!owns) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        budgetRepo.delete(item);
        return Map.of("deleted", true);
    }

    // ==================== 3. MOVIE PROMOTIONS / INFLUENCERS ====================
    @GetMapping("/movie-promotions")
    @Transactional(readOnly = true)
    public Map<String, Object> listPromotions(HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        List<CastingProject> projs = myProjects(ph);
        Set<Long> projIds = new HashSet<>(projs.stream().map(CastingProject::getId).toList());
        List<Map<String, Object>> campaigns = promoRepo.findAll().stream()
                .filter(c -> ph.getId().equals(c.getProductionHouseId())
                        || (c.getProjectId() != null && projIds.contains(c.getProjectId())))
                .map(c -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", c.getId());
                    m.put("campaignCode", c.getCampaignCode());
                    m.put("projectId", c.getProjectId());
                    m.put("movieTitle", c.getMovieTitle());
                    m.put("deliverableType", c.getDeliverableType());
                    m.put("budgetPerInfluencer", c.getBudgetPerInfluencer());
                    m.put("targetLanguage", c.getTargetLanguage());
                    m.put("targetRegion", c.getTargetRegion());
                    m.put("status", c.getStatus());
                    return m;
                }).toList();
        return Map.of("projects", projs.stream().map(this::projMini).toList(), "campaigns", campaigns);
    }

    @PostMapping("/movie-promotions")
    @Transactional
    public ResponseEntity<Map<String, Object>> createPromotion(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        Long projectId = parseLong(body.get("projectId"));
        CastingProject proj = projectId != null ? requireMyProject(ph, projectId) : null;
        PromotionCampaign c = new PromotionCampaign();
        c.setCampaignCode("MPC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        c.setCastingCompanyId(proj != null && proj.getCompanyId() != null ? proj.getCompanyId() : 0L);
        c.setProductionHouseId(ph.getId());
        c.setProjectId(proj != null ? proj.getId() : null);
        c.setMovieTitle(str(body.get("movieTitle"), proj != null ? proj.getProjectTitle() : "Movie Campaign"));
        c.setDeliverableType(str(body.get("deliverableType"), "Instagram Reel"));
        c.setBudgetPerInfluencer(parseDecimal(body.get("budgetPerInfluencer")));
        c.setTargetLanguage(str(body.get("targetLanguage"), proj != null ? proj.getProjectLanguage() : "Hindi"));
        c.setTargetRegion(str(body.get("targetRegion"), ph.getState()));
        c.setGuidelines(str(body.get("guidelines"), ""));
        c.setStatus("ACTIVE");
        c = promoRepo.save(c);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", c.getId(), "campaignCode", c.getCampaignCode()));
    }

    // ==================== 4. CAST BOARD (ROLES) ====================
    @GetMapping("/cast-board")
    @Transactional(readOnly = true)
    public Map<String, Object> listCastBoard(HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        List<CastingProject> projs = myProjects(ph);
        Set<Long> projIds = new HashSet<>(projs.stream().map(CastingProject::getId).toList());
        List<Map<String, Object>> roles = reqRepo.findAll().stream()
                .filter(r -> ph.getId().equals(r.getProductionHouseId())
                        || (r.getProject() != null && projIds.contains(r.getProject().getId())))
                .map(r -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", r.getId());
                    m.put("projectId", r.getProject() != null ? r.getProject().getId() : null);
                    m.put("projectTitle", r.getProject() != null ? r.getProject().getProjectTitle() : "—");
                    m.put("characterName", r.getCharacterName());
                    m.put("roleTitle", r.getRoleTitle());
                    m.put("gender", r.getGenderPreference());
                    m.put("ageMin", r.getAgeMin());
                    m.put("ageMax", r.getAgeMax());
                    m.put("languagesRequired", r.getLanguage());
                    m.put("status", r.getStatus());
                    return m;
                }).toList();
        return Map.of("projects", projs.stream().map(this::projMini).toList(), "roles", roles);
    }

    @PostMapping("/cast-board")
    @Transactional
    public ResponseEntity<Map<String, Object>> createRole(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        CastingProject proj = requireMyProject(ph, parseLong(body.get("projectId")));
        ActingRequirement ar = new ActingRequirement();
        ar.setProject(proj);
        ar.setCompanyId(proj.getCompanyId() != null ? proj.getCompanyId() : 0L);
        ar.setProductionHouseId(ph.getId());
        ar.setCharacterName(str(body.get("characterName"), "Character"));
        ar.setRoleTitle(str(body.get("roleTitle"), ar.getCharacterName()));
        ar.setGenderPreference(str(body.get("gender"), "Any"));
        ar.setAgeMin(parseInt(body.get("ageMin"), 18));
        ar.setAgeMax(parseInt(body.get("ageMax"), 40));
        ar.setLanguage(str(body.get("languagesRequired"), proj.getProjectLanguage()));
        ar.setStatus("OPEN");
        ar = reqRepo.save(ar);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", ar.getId()));
    }

    // ==================== 5. MOVIES & REELS ====================
    @GetMapping("/movies-reels")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listMoviesReels(HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        return readReels(ph.getShowreelVideosJson());
    }

    @PostMapping("/movies-reels")
    @Transactional
    public ResponseEntity<List<Map<String, Object>>> addMovieReel(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        List<Map<String, Object>> reels = new ArrayList<>(readReels(ph.getShowreelVideosJson()));
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", UUID.randomUUID().toString());
        item.put("title", str(body.get("title"), "Movie Reel"));
        item.put("videoUrl", str(body.get("videoUrl"), ""));
        item.put("category", str(body.get("category"), "Trailer"));
        item.put("description", str(body.get("description"), ""));
        item.put("releaseYear", str(body.get("releaseYear"), ""));
        item.put("genre", str(body.get("genre"), ""));
        item.put("addedAt", LocalDateTime.now().toString());
        reels.add(0, item);
        ph.setShowreelVideosJson(writeJson(reels));
        phRepo.save(ph);
        return ResponseEntity.status(HttpStatus.CREATED).body(reels);
    }

    @PostMapping(value = "/movies-reels/upload", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<List<Map<String, Object>>> uploadMovieReel(
            @RequestParam("title") String title,
            @RequestParam(value = "category", defaultValue = "Full Movie") String category,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "releaseYear", required = false) String releaseYear,
            @RequestParam(value = "genre", required = false) String genre,
            @RequestParam(value = "videoUrl", required = false) String videoUrl,
            @RequestParam(value = "videoFile", required = false) org.springframework.web.multipart.MultipartFile videoFile,
            @RequestParam(value = "posterFile", required = false) org.springframework.web.multipart.MultipartFile posterFile,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePc(req);
        String finalVideoUrl = str(videoUrl, "");
        long fileSizeBytes = 0L;
        String storedFileName = "";
        if (videoFile != null && !videoFile.isEmpty()) {
            try {
                java.nio.file.Path dir = java.nio.file.Paths.get("./uploads/ph-movies");
                java.nio.file.Files.createDirectories(dir);
                String orig = videoFile.getOriginalFilename() != null
                        ? videoFile.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_")
                        : "movie.mp4";
                storedFileName = System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 6) + "_" + orig;
                java.nio.file.Path dest = dir.resolve(storedFileName);
                try (java.io.InputStream in = videoFile.getInputStream()) {
                    java.nio.file.Files.copy(in, dest, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                finalVideoUrl = "/uploads/ph-movies/" + storedFileName;
                fileSizeBytes = videoFile.getSize();
            } catch (java.io.IOException ex) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save movie file: " + ex.getMessage());
            }
        }
        if (finalVideoUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please upload a movie/video file or provide a Video URL.");
        }
        String posterUrl = "";
        if (posterFile != null && !posterFile.isEmpty()) {
            try {
                java.nio.file.Path dir = java.nio.file.Paths.get("./uploads/ph-movies");
                java.nio.file.Files.createDirectories(dir);
                String orig = posterFile.getOriginalFilename() != null
                        ? posterFile.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_")
                        : "poster.jpg";
                String pName = "poster_" + System.currentTimeMillis() + "_" + orig;
                java.nio.file.Path dest = dir.resolve(pName);
                try (java.io.InputStream in = posterFile.getInputStream()) {
                    java.nio.file.Files.copy(in, dest, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                posterUrl = "/uploads/ph-movies/" + pName;
            } catch (java.io.IOException ex) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save poster image.");
            }
        }

        List<Map<String, Object>> reels = new ArrayList<>(readReels(ph.getShowreelVideosJson()));
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", UUID.randomUUID().toString());
        item.put("title", str(title, "Movie Reel"));
        item.put("videoUrl", finalVideoUrl);
        item.put("posterUrl", posterUrl);
        item.put("category", str(category, "Full Movie"));
        item.put("description", str(description, ""));
        item.put("releaseYear", str(releaseYear, ""));
        item.put("genre", str(genre, ""));
        item.put("fileSizeBytes", fileSizeBytes);
        item.put("uploadedFile", !storedFileName.isEmpty());
        item.put("addedAt", LocalDateTime.now().toString());
        reels.add(0, item);
        ph.setShowreelVideosJson(writeJson(reels));
        phRepo.save(ph);
        if (userDashboardFlowService != null) {
            userDashboardFlowService.notifyMovieReleaseToUsers(
                    ph.getCompanyName(),
                    str(item.get("title"), "Movie Reel"),
                    str(item.get("category"), "Trailer"),
                    ph.getId()
            );
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(reels);
    }

    @DeleteMapping("/movies-reels/{itemId}")
    @Transactional
    public List<Map<String, Object>> deleteMovieReel(@PathVariable String itemId, HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        List<Map<String, Object>> remaining = readReels(ph.getShowreelVideosJson()).stream()
                .filter(m -> !itemId.equals(String.valueOf(m.get("id"))))
                .toList();
        ph.setShowreelVideosJson(writeJson(remaining));
        phRepo.save(ph);
        return remaining;
    }

    // ==================== 6. CASTING POSTS (AUTO-PUBLISHED CALLS + STUDIO POSTS) ====================
    @GetMapping("/casting-posts")
    @Transactional(readOnly = true)
    public Map<String, Object> listCastingPosts(HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        List<FaceRequest> myReqs = faceRequestRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId());
        List<Map<String, Object>> calls = new ArrayList<>();
        for (FaceRequest fr : myReqs) {
            Optional<CastingCallPost> postOpt = castingCallRepo.findFirstByFaceRequestIdOrderByIdDesc(fr.getId());
            if (postOpt.isEmpty()) continue;
            CastingCallPost post = postOpt.get();
            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("id", post.getId());
            cm.put("faceRequestId", fr.getId());
            cm.put("postCode", post.getPostCode());
            cm.put("title", post.getTitle());
            cm.put("synopsis", post.getSynopsis());
            cm.put("auditionLocation", post.getAuditionLocation());
            cm.put("status", post.getStatus());
            cm.put("castingCompanyName", fr.getCastingCompany().getCompanyName());
            cm.put("applicationsCount", callAppRepo.findByCastingCallPostIdOrderByAppliedAtDescIdDesc(post.getId()).size());
            cm.put("publishedAt", post.getPublishedAt() != null ? post.getPublishedAt().toString() : null);
            calls.add(cm);
        }
        List<Map<String, Object>> socialPosts = castingPostRepo.findAll().stream()
                .filter(p -> ph.getId().equals(p.getProductionHouseId()))
                .map(p -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", p.getId());
                    m.put("title", p.getTitle());
                    m.put("description", p.getDescription());
                    m.put("postDate", p.getPostDate() != null ? p.getPostDate().toString() : null);
                    m.put("category", p.getCategory());
                    return m;
                }).toList();
        return Map.of("castingCalls", calls, "socialPosts", socialPosts);
    }

    @PatchMapping("/casting-posts/{postId}")
    @Transactional
    public Map<String, Object> updateCastingCallPublicFields(@PathVariable Long postId, @RequestBody Map<String, Object> body, HttpServletRequest req) {
        ProductionHouse ph = requirePc(req);
        CastingCallPost post = castingCallRepo.findById(postId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting Call post not found."));
        if (post.getProductionHouse() == null || !ph.getId().equals(post.getProductionHouse().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to edit this Casting Call post.");
        }
        if (body.containsKey("title") && body.get("title") != null && !String.valueOf(body.get("title")).isBlank()) {
            post.setTitle(String.valueOf(body.get("title")).trim());
        }
        if (body.containsKey("synopsis")) {
            post.setSynopsis(body.get("synopsis") != null ? String.valueOf(body.get("synopsis")).trim() : null);
        }
        if (body.containsKey("auditionLocation")) {
            post.setAuditionLocation(body.get("auditionLocation") != null ? String.valueOf(body.get("auditionLocation")).trim() : null);
        }
        post.setUpdatedAt(LocalDateTime.now());
        post = castingCallRepo.save(post);
        return Map.of("id", post.getId(), "title", post.getTitle(), "status", post.getStatus());
    }

    private Map<String, Object> projMini(CastingProject p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("projectTitle", p.getProjectTitle());
        m.put("status", p.getStatus());
        return m;
    }

    private List<Map<String, Object>> readReels(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String writeJson(Object obj) {
        try { return objectMapper.writeValueAsString(obj); } catch (Exception ex) { return "[]"; }
    }

    private static String str(Object o, String fallback) {
        if (o == null) return fallback;
        String s = String.valueOf(o).trim();
        return s.isEmpty() ? fallback : s;
    }

    private static Long parseLong(Object o) {
        if (o == null) return null;
        try { return Long.valueOf(String.valueOf(o).trim()); } catch (Exception ex) { return null; }
    }

    private static int parseInt(Object o, int fallback) {
        if (o == null) return fallback;
        try { return Integer.parseInt(String.valueOf(o).trim()); } catch (Exception ex) { return fallback; }
    }

    private static BigDecimal parseDecimal(Object o) {
        if (o == null) return BigDecimal.ZERO;
        try { return new BigDecimal(String.valueOf(o).trim()); } catch (Exception ex) { return BigDecimal.ZERO; }
    }

    private static LocalDate parseDate(Object o, LocalDate fallback) {
        if (o == null) return fallback;
        try { return LocalDate.parse(String.valueOf(o).trim()); } catch (Exception ex) { return fallback; }
    }
}
