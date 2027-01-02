package com.example.demo.service;

import com.example.demo.model.ActorConnectionRequest;
import com.example.demo.model.ProductionHouse;
import com.example.demo.model.ProductionProject;
import com.example.demo.model.UserAccount;
import com.example.demo.repository.ActorConnectionRequestRepository;
import com.example.demo.repository.ProductionHouseRepository;
import com.example.demo.repository.ProductionProjectRepository;
import com.example.demo.repository.UserAccountRepository;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingProject;
import in.sp.main.entity.ProductionScheduleItem;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.repository.ProductionScheduleItemRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
public class ActorConnectionService {

    private final ActorConnectionRequestRepository reqRepo;
    private final ArtistProfileRepository artistRepo;
    private final ProductionHouseRepository phRepo;
    private final ProductionProjectRepository projectRepo;
    private final UserAccountRepository userRepo;
    private final CastingProjectRepository castingProjectRepo;
    private final ProductionScheduleItemRepository scheduleRepo;

    public ActorConnectionService(
            ActorConnectionRequestRepository reqRepo,
            ArtistProfileRepository artistRepo,
            ProductionHouseRepository phRepo,
            ProductionProjectRepository projectRepo,
            UserAccountRepository userRepo,
            CastingProjectRepository castingProjectRepo,
            ProductionScheduleItemRepository scheduleRepo
    ) {
        this.reqRepo = reqRepo;
        this.artistRepo = artistRepo;
        this.phRepo = phRepo;
        this.projectRepo = projectRepo;
        this.userRepo = userRepo;
        this.castingProjectRepo = castingProjectRepo;
        this.scheduleRepo = scheduleRepo;
    }

    public List<Map<String, Object>> exploreActors(
            String q,
            String roleType,
            Integer minAge,
            Integer maxAge,
            String language,
            String location,
            String experience,
            Boolean verified
    ) {
        String query = lower(q);
        String roleFilter = lower(roleType);
        String langFilter = lower(language);
        String locFilter = lower(location);
        String expFilter = lower(experience);

        List<ArtistProfile> artists = artistRepo.findAll();
        List<Map<String, Object>> out = new ArrayList<>();
        for (ArtistProfile a : artists) {
            if (Boolean.TRUE.equals(verified) && !a.isProfileVerified() && !"Verified".equalsIgnoreCase(a.getVerificationStatus())) {
                continue;
            }
            if (!roleFilter.isEmpty()) {
                String roles = (safe(a.getCategory()) + " " + safe(a.getSecondaryRoles())).toLowerCase(Locale.ROOT);
                if (!roles.contains(roleFilter)) continue;
            }
            if (minAge != null && a.getAge() < minAge) continue;
            if (maxAge != null && a.getAge() > maxAge) continue;
            if (!langFilter.isEmpty() && !safe(a.getLanguages()).toLowerCase(Locale.ROOT).contains(langFilter)) continue;
            if (!locFilter.isEmpty() && !safe(a.getCity()).toLowerCase(Locale.ROOT).contains(locFilter)) continue;
            if (!expFilter.isEmpty() && !safe(a.getExpertise()).toLowerCase(Locale.ROOT).contains(expFilter)) continue;
            if (!query.isEmpty()) {
                String hay = (safe(a.getFullName()) + " " + safe(a.getCategory()) + " " + safe(a.getCity()) + " " + safe(a.getLanguages()) + " " + safe(a.getSkills()) + " " + safe(a.getBio())).toLowerCase(Locale.ROOT);
                if (!hay.contains(query)) continue;
            }

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("fullName", a.getFullName());
            m.put("category", a.getCategory());
            m.put("secondaryRoles", a.getSecondaryRoles());
            m.put("gender", a.getGender());
            m.put("age", a.getAge());
            m.put("city", a.getCity());
            m.put("expertise", a.getExpertise());
            m.put("languages", a.getLanguages());
            m.put("bio", a.getBio());
            m.put("avatarUrl", a.getAvatarUrl());
            m.put("hasVideo", a.isHasVideo());
            m.put("videoTitle", a.getVideoTitle());
            m.put("videoUrl", a.getVideoUrl());
            m.put("skills", a.getSkills());
            m.put("verified", a.isProfileVerified() || "Verified".equalsIgnoreCase(a.getVerificationStatus()));
            m.put("verificationStatus", a.getVerificationStatus());
            out.add(m);
        }
        return out;
    }

    @Transactional
    public Map<String, Object> sendConnectionRequest(ProductionHouse ph, Map<String, Object> body) {
        Long artistId = parseLong(body.get("artistId"));
        if (artistId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "artistId is required");
        ArtistProfile artist = artistRepo.findById(artistId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Actor profile not found"));

        String roleName = trimTo(body.get("roleName"), 160);
        if (roleName == null || roleName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "roleName is required");
        }

        Long projectId = parseLong(body.get("productionProjectId"));
        String projectTitle = trimTo(body.get("projectTitle"), 220);
        if (projectId != null) {
            ProductionProject proj = projectRepo.findByIdAndProductionHouseId(projectId, ph.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project does not belong to your production house"));
            projectTitle = proj.getProjectTitle();
        }

        ActorConnectionRequest req = new ActorConnectionRequest();
        req.setProductionHouseId(ph.getId());
        req.setProductionProjectId(projectId);
        req.setProjectTitle(projectTitle);
        req.setRoleName(roleName);
        req.setArtistId(artist.getId());
        req.setActorName(artist.getFullName());
        req.setActorEmail(artist.getEmail());
        if (artist.getEmail() != null && !artist.getEmail().isBlank()) {
            userRepo.findByEmailIgnoreCase(artist.getEmail()).ifPresent(u -> req.setActorUserId(u.getId()));
        }
        req.setMessage(trimTo(body.get("message"), 2000));
        req.setStatus("REQUESTED");
        req.setCreatedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        return toMap(reqRepo.save(req));
    }

    public List<Map<String, Object>> listForProductionHouse(ProductionHouse ph, String status) {
        List<ActorConnectionRequest> list = (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status))
                ? reqRepo.findByProductionHouseIdOrderByUpdatedAtDescIdDesc(ph.getId())
                : reqRepo.findByProductionHouseIdAndStatusIgnoreCaseOrderByUpdatedAtDescIdDesc(ph.getId(), status.trim());
        return list.stream().map(this::toMap).toList();
    }

    public List<Map<String, Object>> listForActor(UserAccount actor) {
        Map<Long, ActorConnectionRequest> merged = new LinkedHashMap<>();
        for (ActorConnectionRequest r : reqRepo.findByActorUserIdOrderByUpdatedAtDescIdDesc(actor.getId())) {
            merged.put(r.getId(), r);
        }
        if (actor.getEmail() != null && !actor.getEmail().isBlank()) {
            for (ActorConnectionRequest r : reqRepo.findByActorEmailIgnoreCaseOrderByUpdatedAtDescIdDesc(actor.getEmail())) {
                merged.putIfAbsent(r.getId(), r);
            }
        }
        return merged.values().stream().map(this::toMap).toList();
    }

    @Transactional
    public Map<String, Object> respondAsActor(UserAccount actor, Long id, String action, String note) {
        ActorConnectionRequest req = reqRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found"));
        boolean ownsById = req.getActorUserId() != null && req.getActorUserId().equals(actor.getId());
        boolean ownsByEmail = req.getActorEmail() != null && actor.getEmail() != null && req.getActorEmail().equalsIgnoreCase(actor.getEmail());
        if (!ownsById && !ownsByEmail) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this connection request");
        }
        if (!"REQUESTED".equalsIgnoreCase(req.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request has already been responded to");
        }
        String act = action == null ? "" : action.trim().toUpperCase(Locale.ROOT);
        if ("ACCEPT".equals(act) || "ACCEPTED".equals(act)) {
            req.setStatus("ACCEPTED");
            req.setActorUserId(actor.getId());
        } else if ("DECLINE".equals(act) || "DECLINED".equals(act)) {
            req.setStatus("DECLINED");
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action must be ACCEPT or DECLINE");
        }
        req.setResponseNote(trimTo(note, 1000));
        req.setUpdatedAt(LocalDateTime.now());
        return toMap(reqRepo.save(req));
    }

    @Transactional
    public Map<String, Object> scheduleAudition(ProductionHouse ph, Long id, Map<String, Object> body) {
        ActorConnectionRequest req = reqRepo.findByIdAndProductionHouseId(id, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found"));
        if (!Set.of("ACCEPTED", "AUDITION_SCHEDULED", "SHORTLISTED").contains(req.getStatus().toUpperCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Actor must accept the connection request before scheduling an audition");
        }
        String mode = trimTo(body.get("auditionMode"), 40);
        if (mode == null || mode.isBlank()) mode = "ONLINE_SPLIT_SCREEN";
        req.setAuditionMode(mode.toUpperCase(Locale.ROOT));

        String dtStr = trimTo(body.get("auditionDateTime"), 60);
        if (dtStr != null && !dtStr.isBlank()) {
            try {
                req.setAuditionDateTime(LocalDateTime.parse(dtStr));
            } catch (DateTimeParseException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid auditionDateTime format (use ISO-8601, e.g. 2026-12-30T14:00)");
            }
        }
        req.setAuditionLocationOrLink(trimTo(body.get("auditionLocationOrLink"), 500));
        req.setScriptInstructions(trimTo(body.get("scriptInstructions"), 3000));
        req.setStatus("AUDITION_SCHEDULED");
        req.setUpdatedAt(LocalDateTime.now());
        return toMap(reqRepo.save(req));
    }

    @Transactional
    public Map<String, Object> decideAfterAudition(ProductionHouse ph, Long id, String decision, String note) {
        ActorConnectionRequest req = reqRepo.findByIdAndProductionHouseId(id, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found"));
        String dec = decision == null ? "" : decision.trim().toUpperCase(Locale.ROOT);
        if ("SHORTLIST".equals(dec) || "SHORTLISTED".equals(dec)) {
            req.setStatus("SHORTLISTED");
        } else if ("HIRE".equals(dec) || "HIRED".equals(dec)) {
            req.setStatus("HIRED");
            req.setHiredAt(LocalDateTime.now());
            // Auto-link to Production Schedule if a CastingProject exists
            try {
                List<CastingProject> projects = castingProjectRepo.findAll();
                CastingProject match = projects.stream()
                        .filter(p -> req.getProjectTitle() != null && p.getProjectTitle() != null && p.getProjectTitle().equalsIgnoreCase(req.getProjectTitle()))
                        .findFirst()
                        .orElse(null);
                if (match != null) {
                    ProductionScheduleItem item = new ProductionScheduleItem();
                    item.setProject(match);
                    item.setCompanyId(match.getCompanyId() != null ? match.getCompanyId() : ph.getId());
                    item.setProductionHouseId(ph.getId());
                    item.setScheduleDate(LocalDate.now().plusDays(7));
                    item.setLocationName("Studio / To Be Assigned");
                    item.setSceneTitle((req.getProjectTitle() != null ? req.getProjectTitle() : "Project") + " — " + req.getRoleName() + " (" + req.getActorName() + ")");
                    item.setSceneNotes("Auto-added upon hiring actor via Explore Actors.");
                    item.setStatus("SCHEDULED");
                    artistRepo.findById(req.getArtistId()).ifPresent(a -> item.getAssignedArtists().add(a));
                    ProductionScheduleItem saved = scheduleRepo.save(item);
                    req.setScheduleItemId(saved.getId());
                }
            } catch (Exception ignored) {
                // Keep hiring successful even if no linked CastingProject schedule exists yet
            }
        } else if ("DECLINE".equals(dec) || "DECLINED".equals(dec)) {
            req.setStatus("DECLINED");
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Decision must be SHORTLIST, HIRE, or DECLINE");
        }
        if (note != null && !note.isBlank()) {
            req.setResponseNote(trimTo(note, 1000));
        }
        req.setUpdatedAt(LocalDateTime.now());
        return toMap(reqRepo.save(req));
    }

    private Map<String, Object> toMap(ActorConnectionRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("productionHouseId", r.getProductionHouseId());
        m.put("productionProjectId", r.getProductionProjectId());
        m.put("projectTitle", r.getProjectTitle());
        m.put("roleName", r.getRoleName());
        m.put("artistId", r.getArtistId());
        m.put("actorUserId", r.getActorUserId());
        m.put("actorName", r.getActorName());
        m.put("actorEmail", r.getActorEmail());
        m.put("message", r.getMessage());
        m.put("status", r.getStatus());
        m.put("responseNote", r.getResponseNote());
        m.put("auditionMode", r.getAuditionMode());
        m.put("auditionDateTime", r.getAuditionDateTime());
        m.put("auditionLocationOrLink", r.getAuditionLocationOrLink());
        m.put("scriptInstructions", r.getScriptInstructions());
        m.put("scheduleItemId", r.getScheduleItemId());
        m.put("hiredAt", r.getHiredAt());
        m.put("createdAt", r.getCreatedAt());
        m.put("updatedAt", r.getUpdatedAt());

        phRepo.findById(r.getProductionHouseId()).ifPresent(ph -> {
            m.put("productionHouseName", ph.getCompanyName());
            m.put("productionHouseCity", ph.getCity());
        });
        artistRepo.findById(r.getArtistId()).ifPresent(a -> {
            m.put("avatarUrl", a.getAvatarUrl());
            m.put("actorCity", a.getCity());
            m.put("actorCategory", a.getCategory());
            m.put("actorLanguages", a.getLanguages());
            m.put("actorAge", a.getAge());
            m.put("actorExpertise", a.getExpertise());
            m.put("actorVerified", a.isProfileVerified() || "Verified".equalsIgnoreCase(a.getVerificationStatus()));
        });
        return m;
    }

    private static String safe(String s) { return s == null ? "" : s; }
    private static String lower(String s) { return s == null ? "" : s.trim().toLowerCase(Locale.ROOT); }
    private static String trimTo(Object v, int max) {
        if (v == null) return null;
        String s = String.valueOf(v).trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
    private static Long parseLong(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return null;
        try { return Long.parseLong(s); } catch (NumberFormatException e) { return null; }
    }
}
