package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import in.sp.main.entity.*;
import in.sp.main.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Synchronizes accepted Production House Face Requests with Casting Company Working Projects
 * (CastingProject + ActingRequirement) and links all sub-modules cleanly by projectId.
 */
@Service
public class FaceRequestCastingProjectSyncService {

    private final CastingProjectRepository projectRepo;
    private final ActingRequirementRepository actingReqRepo;
    private final ProjectApplicationRepository projectAppRepo;
    private final AuditionScheduleRepository audScheduleRepo;
    private final FaceRequestRepository faceRequestRepo;
    private final CastingCharacterRepository charRepo;
    private final CastingCallPostRepository castingCallRepo;
    private final AuditionInviteRepository inviteRepo;
    private final CastingCallApplicationRepository callAppRepo;
    private final AuditionRepository frAuditionRepo;
    private final ShortlistedProfileRepository shortlistRepo;
    private final ProductionConfirmationRepository confirmationRepo;
    private final BookingOfferRepository bookingOfferRepo;
    private final MessageThreadRepository threadRepo;

    public FaceRequestCastingProjectSyncService(
            CastingProjectRepository projectRepo,
            ActingRequirementRepository actingReqRepo,
            ProjectApplicationRepository projectAppRepo,
            AuditionScheduleRepository audScheduleRepo,
            FaceRequestRepository faceRequestRepo,
            CastingCharacterRepository charRepo,
            CastingCallPostRepository castingCallRepo,
            AuditionInviteRepository inviteRepo,
            CastingCallApplicationRepository callAppRepo,
            AuditionRepository frAuditionRepo,
            ShortlistedProfileRepository shortlistRepo,
            ProductionConfirmationRepository confirmationRepo,
            BookingOfferRepository bookingOfferRepo,
            MessageThreadRepository threadRepo
    ) {
        this.projectRepo = projectRepo;
        this.actingReqRepo = actingReqRepo;
        this.projectAppRepo = projectAppRepo;
        this.audScheduleRepo = audScheduleRepo;
        this.faceRequestRepo = faceRequestRepo;
        this.charRepo = charRepo;
        this.castingCallRepo = castingCallRepo;
        this.inviteRepo = inviteRepo;
        this.callAppRepo = callAppRepo;
        this.frAuditionRepo = frAuditionRepo;
        this.shortlistRepo = shortlistRepo;
        this.confirmationRepo = confirmationRepo;
        this.bookingOfferRepo = bookingOfferRepo;
        this.threadRepo = threadRepo;
    }

    /**
     * Creates or synchronizes the CastingProject linked to an accepted FaceRequest.
     * Never creates a project for SENT or REJECTED requests (or unaccepted CANCELLED requests).
     */
    @Transactional
    public CastingProject ensureProjectForAcceptedFaceRequest(FaceRequest fr) {
        if (fr == null || fr.getId() == null) return null;
        String frStatus = upper(fr.getStatus());
        Optional<CastingProject> existingOpt = projectRepo.findBySourceFaceRequestId(fr.getId());
        if ("SENT".equals(frStatus) || "REJECTED".equals(frStatus)) {
            return existingOpt.orElse(null);
        }
        if ("CANCELLED".equals(frStatus) && existingOpt.isEmpty() && fr.getCastingRespondedAt() == null) {
            return null;
        }

        CastingProject p = existingOpt.orElseGet(CastingProject::new);
        CastingCompany cc = fr.getCastingCompany();
        ProductionHouse ph = fr.getProductionHouse();

        p.setCompanyId(cc.getId());
        p.setSourceFaceRequestId(fr.getId());
        p.setProductionHouseId(ph.getId());
        p.setProductionHouseVerified(ph.isVerifiedBadge());
        p.setProjectSource("FACE_REQUEST");
        p.setProjectTitle(notBlank(fr.getProjectName()) ? fr.getProjectName().trim() : "Untitled Movie");
        p.setProjectType(notBlank(fr.getProjectType()) ? fr.getProjectType().trim() : "Film");
        p.setProductionHouseName(ph.getCompanyName());
        p.setCastingCompanyName(cc.getCompanyName());
        String syn = notBlank(fr.getSynopsis()) ? fr.getSynopsis().trim()
                : "Casting project received from " + ph.getCompanyName() + " (" + fr.getRequestCode() + ")";
        p.setProjectDetails(syn);
        p.setStoryline(fr.getSynopsis());
        p.setProjectLanguage(notBlank(fr.getLanguage()) ? fr.getLanguage().trim() : "Hindi");
        p.setLocation(notBlank(fr.getShootLocation()) ? fr.getShootLocation().trim() : cc.getCity());
        p.setAuditionLocation(notBlank(fr.getShootLocation()) ? fr.getShootLocation().trim() : cc.getCity());
        p.setAuditionDate(fr.getAuditionStartDate());
        LocalDate applyDeadline = fr.getAuditionEndDate() != null ? fr.getAuditionEndDate()
                : (fr.getShootEndDate() != null ? fr.getShootEndDate() : LocalDate.now().plusDays(45));
        p.setLastDateToApply(applyDeadline);
        p.setExpiryDate(applyDeadline);
        p.setShootingStartDate(fr.getShootStartDate());
        p.setShootingEndDate(fr.getShootEndDate());
        if (p.getId() == null) {
            p.setPostedDate(fr.getCastingRespondedAt() != null ? fr.getCastingRespondedAt().toLocalDate() : LocalDate.now());
            p.setLastViewedDate(LocalDate.now());
        }
        p.setTargetCategory("Actor");
        // Strictly never copy PC confidential per-actor fees into public/shared CastingProject.budget
        p.setPaymentType("Paid");
        p.setBudget("Confidential (Private to Studio)");
        p.setPaymentBasis("Per project");

        List<CastingCharacter> chars = charRepo.findByFaceRequestIdOrderByIdAsc(fr.getId());
        if (!chars.isEmpty()) {
            CastingCharacter primary = chars.get(0);
            int totalNeeded = chars.stream().mapToInt(c -> c.getActorsNeeded() != null ? c.getActorsNeeded() : 1).sum();
            p.setCharacterName(chars.size() == 1 ? primary.getName() : primary.getName() + " +" + (chars.size() - 1) + " more");
            p.setRoleDescription(primary.getRoleDescription());
            p.setTargetGender(notBlank(primary.getGender()) ? primary.getGender() : "Any");
            p.setAgeMin(primary.getAgeMin() != null ? primary.getAgeMin() : 18);
            p.setAgeMax(primary.getAgeMax() != null ? primary.getAgeMax() : 45);
            p.setArtistsRequiredCount(Math.max(1, totalNeeded));
        }

        CastingCallPost post = castingCallRepo.findFirstByFaceRequestIdOrderByIdDesc(fr.getId()).orElse(null);
        String wfStatus = resolveWorkflowStatus(frStatus, post);
        p.setWorkflowStatus(wfStatus);
        applyLifecycleStatusFromWorkflow(p, frStatus, wfStatus, post);

        CastingProject savedProject = projectRepo.save(p);
        Map<Long, ActingRequirement> reqByCharId = syncCharactersToRequirements(savedProject, cc, chars, post);
        linkFaceRequestRecordsToProject(fr, savedProject, reqByCharId);
        return savedProject;
    }

    /**
     * Marks legacy CC-created projects (pre-refactor) and creates projects for previously accepted FaceRequests.
     */
    @Transactional
    public Map<String, Object> migrateExistingData() {
        int legacyMarked = 0;
        for (CastingProject p : projectRepo.findAll()) {
            if (p.getSourceFaceRequestId() == null && !notBlank(p.getProjectSource())) {
                p.setProjectSource("LEGACY_CC");
                if (!notBlank(p.getWorkflowStatus())) {
                    p.setWorkflowStatus(upper(p.getStatus()).isBlank() ? "ACTIVE" : upper(p.getStatus()));
                }
                projectRepo.save(p);
                legacyMarked++;
            }
        }

        int projectsCreatedOrSynced = 0;
        for (FaceRequest fr : faceRequestRepo.findAll()) {
            String st = upper(fr.getStatus());
            if ("SENT".equals(st) || "REJECTED".equals(st)) continue;
            if ("CANCELLED".equals(st) && fr.getCastingRespondedAt() == null && projectRepo.findBySourceFaceRequestId(fr.getId()).isEmpty()) {
                continue;
            }
            if (ensureProjectForAcceptedFaceRequest(fr) != null) {
                projectsCreatedOrSynced++;
            }
        }
        return Map.of("legacyMarked", legacyMarked, "acceptedFaceRequestProjectsSynced", projectsCreatedOrSynced);
    }

    /**
     * Keeps FaceRequest status & CastingProject in sync when a Casting Company schedules/invites from Casting Ops.
     */
    @Transactional
    public void onOpsAuditionScheduled(CastingProject project, AuditionSchedule au, ArtistProfile artist, String roleName) {
        if (project == null || project.getSourceFaceRequestId() == null) return;
        FaceRequest fr = faceRequestRepo.findById(project.getSourceFaceRequestId()).orElse(null);
        if (fr == null) return;

        String st = upper(fr.getStatus());
        if ("SENT".equals(st) || "REJECTED".equals(st) || "CANCELLED".equals(st)) {
            throw new IllegalStateException("Cannot schedule auditions on a Face Request that is not accepted.");
        }

        List<CastingCharacter> chars = charRepo.findByFaceRequestIdOrderByIdAsc(fr.getId());
        CastingCharacter matchedChar = chars.stream()
                .filter(c -> roleName != null && c.getName() != null && c.getName().equalsIgnoreCase(roleName.trim()))
                .findFirst()
                .orElse(chars.isEmpty() ? null : chars.get(0));

        if (matchedChar != null) {
            boolean alreadyInvited = frAuditionRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId()).stream()
                    .anyMatch(a -> a.getArtist().getId().equals(artist.getId())
                            && a.getCharacter().getId().equals(matchedChar.getId())
                            && au.getAuditionDate() != null && au.getAuditionDate().equals(a.getScheduledDate()));
            if (!alreadyInvited) {
                String mode = "Offline".equalsIgnoreCase(au.getAuditionMode()) ? "IN_PERSON" : "SELF_TAPE";
                AuditionInvite inv = new AuditionInvite();
                inv.setFaceRequest(fr);
                inv.setProjectId(project.getId());
                inv.setCharacter(matchedChar);
                inv.setCastingCompany(fr.getCastingCompany());
                inv.setArtist(artist);
                inv.setAuditionMode(mode);
                inv.setScheduledDate(au.getAuditionDate());
                inv.setScheduledTime(au.getAuditionTime());
                inv.setLocationOrInstructions(au.getLocationOrLink());
                inv.setInviteMessage(au.getInvitationMessage());
                inv.setCharacterBriefSnapshot(matchedChar.getName() + ": " + (matchedChar.getRoleDescription() != null ? matchedChar.getRoleDescription() : ""));
                inv.setStatus("INVITED");
                inv = inviteRepo.save(inv);

                Audition frAud = new Audition();
                frAud.setFaceRequest(fr);
                frAud.setProjectId(project.getId());
                frAud.setCharacter(matchedChar);
                frAud.setArtist(artist);
                frAud.setAuditionMode(mode);
                frAud.setScheduledDate(au.getAuditionDate());
                frAud.setScheduledTime(au.getAuditionTime());
                frAud.setLocationOrInstructions(au.getLocationOrLink());
                frAud.setAuditionInviteId(inv.getId());
                frAud.setStatus("INVITED");
                frAud = frAuditionRepo.save(frAud);

                inv.setAuditionId(frAud.getId());
                inviteRepo.save(inv);
            }
        }

        if ("ACCEPTED".equals(st) || "CASTING_CALL_LIVE".equals(st)) {
            fr.setStatus("AUDITIONS_IN_PROGRESS");
            if (fr.getAuditionsStartedAt() == null) fr.setAuditionsStartedAt(LocalDateTime.now());
            fr.setUpdatedAt(LocalDateTime.now());
            faceRequestRepo.save(fr);
        }
        ensureProjectForAcceptedFaceRequest(fr);
    }

    /**
     * Marks project when the Production House updates or cancels the request after CC acceptance.
     */
    @Transactional
    public void markUpdatedByProductionHouse(FaceRequest fr) {
        if (fr == null || fr.getId() == null) return;
        projectRepo.findBySourceFaceRequestId(fr.getId()).ifPresent(p -> {
            p.setUpdatedByProductionNotice(true);
            p.setUpdatedByProductionAt(LocalDateTime.now());
            projectRepo.save(p);
        });
        ensureProjectForAcceptedFaceRequest(fr);
    }

    public String resolveWorkflowStatus(String frStatusRaw, CastingCallPost post) {
        String frSt = upper(frStatusRaw);
        if ("CANCELLED".equals(frSt)) return "CANCELLED";
        if ("COMPLETED".equals(frSt)) return "COMPLETED";
        if ("BOOKING_IN_PROGRESS".equals(frSt)) return "BOOKING_IN_PROGRESS";
        if ("CONFIRMATION_SENT".equals(frSt)) return "CONFIRMED_BY_PRODUCTION";
        if ("PROFILES_SHARED".equals(frSt)) return "PROFILES_SENT_TO_PRODUCTION";
        if ("AUDITIONS_IN_PROGRESS".equals(frSt)) return "AUDITIONS_IN_PROGRESS";
        if ("CASTING_CALL_LIVE".equals(frSt) || (post != null && "LIVE".equalsIgnoreCase(post.getStatus()))) {
            return "CASTING_CALL_PUBLISHED";
        }
        return "ACCEPTED";
    }

    private void applyLifecycleStatusFromWorkflow(CastingProject p, String frStatus, String wfStatus, CastingCallPost post) {
        if ("CANCELLED".equals(wfStatus)) {
            p.setStatus("CANCELLED");
            p.setProjectStage("Cancelled");
        } else if ("COMPLETED".equals(wfStatus)) {
            p.setStatus("COMPLETED");
            p.setProjectStage("Completed");
        } else if (post != null && "CLOSED".equalsIgnoreCase(post.getStatus()) && "CASTING_CALL_PUBLISHED".equals(wfStatus)) {
            p.setStatus("CLOSED");
            p.setProjectStage("Closed");
        } else if (post != null && "PAUSED".equalsIgnoreCase(post.getStatus())) {
            p.setStatus("PAUSED");
            p.setProjectStage("Paused");
        } else if ("ACCEPTED".equals(wfStatus)) {
            p.setStatus("ACCEPTED");
            p.setProjectStage("Accepted");
        } else {
            p.setStatus("ACTIVE");
            p.setProjectStage(switch (wfStatus) {
                case "CASTING_CALL_PUBLISHED" -> "Casting Call Published";
                case "AUDITIONS_IN_PROGRESS" -> "Auditions in Progress";
                case "PROFILES_SENT_TO_PRODUCTION" -> "Profiles Sent to Production";
                case "CONFIRMED_BY_PRODUCTION" -> "Confirmed by Production";
                case "BOOKING_IN_PROGRESS" -> "Booking in Progress";
                default -> "Casting Open";
            });
        }
    }

    private Map<Long, ActingRequirement> syncCharactersToRequirements(
            CastingProject project,
            CastingCompany cc,
            List<CastingCharacter> chars,
            CastingCallPost post
    ) {
        Map<Long, ActingRequirement> out = new LinkedHashMap<>();
        String reqStatus = (post != null && "LIVE".equalsIgnoreCase(post.getStatus()))
                ? "PUBLISHED"
                : ("CLOSED".equalsIgnoreCase(project.getStatus()) ? "CLOSED" : "DRAFT");
        String boardStage = Set.of("CONFIRMED_BY_PRODUCTION", "BOOKING_IN_PROGRESS", "COMPLETED").contains(project.getWorkflowStatus())
                ? "LOCKED"
                : ("AUDITIONS_IN_PROGRESS".equals(project.getWorkflowStatus()) ? "IN_AUDITION" : "OPEN");

        for (CastingCharacter ch : chars) {
            ActingRequirement req = actingReqRepo.findFirstBySourceCharacterIdAndProjectId(ch.getId(), project.getId())
                    .orElseGet(() -> {
                        ActingRequirement r = new ActingRequirement();
                        r.setProject(project);
                        r.setCompanyId(cc.getId());
                        r.setSourceCharacterId(ch.getId());
                        return r;
                    });
            req.setCharacterName(ch.getName());
            req.setRoleTitle(ch.getName());
            req.setActorType("Actor");
            req.setGenderPreference(notBlank(ch.getGender()) ? ch.getGender() : "Any");
            req.setAgeMin(ch.getAgeMin() != null ? ch.getAgeMin() : 18);
            req.setAgeMax(ch.getAgeMax() != null ? ch.getAgeMax() : 45);
            req.setLanguage(notBlank(ch.getLanguage()) ? ch.getLanguage() : project.getProjectLanguage());
            req.setRequiredSkills(ch.getLookOrSkills());
            req.setLocation(project.getLocation());
            req.setArtistsRequiredCount(ch.getActorsNeeded() != null ? ch.getActorsNeeded() : 1);
            req.setDescription(ch.getRoleDescription());
            req.setApplicationDeadline(project.getLastDateToApply());
            req.setRemuneration(null); // Confidential character budget stays private to FaceRequest workflow
            req.setRemunerationMax(null);
            req.setStatus(reqStatus);
            req.setBoardStage(boardStage);
            req.setUpdatedAt(LocalDateTime.now());
            ActingRequirement saved = actingReqRepo.save(req);
            out.put(ch.getId(), saved);
        }
        return out;
    }

    private void linkFaceRequestRecordsToProject(
            FaceRequest fr,
            CastingProject project,
            Map<Long, ActingRequirement> reqByCharId
    ) {
        Long pid = project.getId();

        for (CastingCallPost post : castingCallRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId())) {
            if (!pid.equals(post.getProjectId())) {
                post.setProjectId(pid);
                castingCallRepo.save(post);
            }
        }
        for (AuditionInvite inv : inviteRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId())) {
            if (!pid.equals(inv.getProjectId())) {
                inv.setProjectId(pid);
                inviteRepo.save(inv);
            }
        }
        for (CastingCallApplication app : callAppRepo.findByFaceRequestIdOrderByAppliedAtDescIdDesc(fr.getId())) {
            if (!pid.equals(app.getProjectId())) {
                app.setProjectId(pid);
                callAppRepo.save(app);
            }
            Long reqId = app.getCharacter() != null && reqByCharId.containsKey(app.getCharacter().getId())
                    ? reqByCharId.get(app.getCharacter().getId()).getId()
                    : null;
            String roleName = app.getCharacter() != null ? app.getCharacter().getName() : "Actor";
            ProjectApplication pa = (reqId != null
                    ? projectAppRepo.findByActingRequirementIdAndArtistId(reqId, app.getArtist().getId())
                    : projectAppRepo.findFirstByProjectIdAndArtistIdOrderByIdDesc(pid, app.getArtist().getId()))
                    .orElseGet(() -> {
                        ProjectApplication npa = new ProjectApplication();
                        npa.setProjectId(pid);
                        npa.setActingRequirementId(reqId);
                        npa.setArtistId(app.getArtist().getId());
                        npa.setRoleName(roleName);
                        npa.setCoverMessage(app.getCoverMessage());
                        npa.setAppliedAt(app.getAppliedAt() != null ? app.getAppliedAt() : LocalDateTime.now());
                        return npa;
                    });
            String mappedAppStatus = mapCallApplicationStatus(app.getStatus());
            if (!Set.of("SELECTED", "CONFIRMED", "OFFER_SENT", "OFFER_ACCEPTED").contains(upper(pa.getStatus()))) {
                pa.setStatus(mappedAppStatus);
            }
            pa.setUpdatedAt(LocalDateTime.now());
            projectAppRepo.save(pa);
        }
        for (Audition au : frAuditionRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId())) {
            if (!pid.equals(au.getProjectId())) {
                au.setProjectId(pid);
                frAuditionRepo.save(au);
            }
            syncFrAuditionToSchedule(fr, project, au, reqByCharId);
        }
        for (ShortlistedProfile sp : shortlistRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId())) {
            if (!pid.equals(sp.getProjectId())) {
                sp.setProjectId(pid);
                shortlistRepo.save(sp);
            }
            syncShortlistToProjectApplication(pid, sp, reqByCharId);
        }
        for (ProductionConfirmation conf : confirmationRepo.findByFaceRequestIdOrderByIdDesc(fr.getId())) {
            if (!pid.equals(conf.getProjectId())) {
                conf.setProjectId(pid);
                confirmationRepo.save(conf);
            }
        }
        for (BookingOffer bo : bookingOfferRepo.findByFaceRequestIdOrderBySentAtDescIdDesc(fr.getId())) {
            if (!pid.equals(bo.getProjectId())) {
                bo.setProjectId(pid);
                bookingOfferRepo.save(bo);
            }
        }
        for (MessageThread mt : threadRepo.findAll()) {
            if (mt.getFaceRequest() != null && fr.getId().equals(mt.getFaceRequest().getId()) && !pid.equals(mt.getProjectId())) {
                mt.setProjectId(pid);
                threadRepo.save(mt);
            }
        }
    }

    private void syncFrAuditionToSchedule(
            FaceRequest fr,
            CastingProject project,
            Audition au,
            Map<Long, ActingRequirement> reqByCharId
    ) {
        Long pid = project.getId();
        Long artistId = au.getArtist().getId();
        String roleName = au.getCharacter() != null ? au.getCharacter().getName() : "Actor";
        LocalDate schedDate = au.getScheduledDate() != null ? au.getScheduledDate() : LocalDate.now().plusDays(1);
        String schedTime = notBlank(au.getScheduledTime()) ? au.getScheduledTime() : "11:00 AM";

        boolean exists = audScheduleRepo.findByCompanyIdOrderByAuditionDateAscIdDesc(fr.getCastingCompany().getId()).stream()
                .anyMatch(s -> pid.equals(s.getProjectId()) && artistId.equals(s.getArtistId())
                        && (schedDate.equals(s.getAuditionDate()) || (roleName != null && roleName.equalsIgnoreCase(s.getRoleName()))));
        if (exists) {
            for (AuditionSchedule s : audScheduleRepo.findByCompanyIdOrderByAuditionDateAscIdDesc(fr.getCastingCompany().getId())) {
                if (pid.equals(s.getProjectId()) && artistId.equals(s.getArtistId())
                        && roleName.equalsIgnoreCase(s.getRoleName())) {
                    if ("COMPLETED".equalsIgnoreCase(au.getStatus())) s.setStatus("COMPLETED");
                    if (au.getRating() != null) s.setRating(au.getRating());
                    if (notBlank(au.getNotes())) s.setFeedback(au.getNotes());
                    if (notBlank(au.getSelfTapeVideoUrl())) s.setAuditionVideoUrl(au.getSelfTapeVideoUrl());
                    s.setUpdatedAt(LocalDateTime.now());
                    audScheduleRepo.save(s);
                }
            }
            return;
        }

        AuditionSchedule s = new AuditionSchedule();
        s.setCompanyId(fr.getCastingCompany().getId());
        s.setProjectId(pid);
        s.setArtistId(artistId);
        s.setRoleName(roleName);
        s.setAuditionMode("IN_PERSON".equalsIgnoreCase(au.getAuditionMode()) ? "Offline" : "Online");
        s.setAuditionDate(schedDate);
        s.setAuditionTime(schedTime);
        s.setLocationOrLink(au.getLocationOrInstructions());
        s.setAuditionVideoUrl(au.getSelfTapeVideoUrl());
        s.setStatus("COMPLETED".equalsIgnoreCase(au.getStatus()) ? "COMPLETED" : "SCHEDULED");
        s.setRating(au.getRating());
        s.setFeedback(au.getNotes());
        s.setCreatedAt(au.getCreatedAt() != null ? au.getCreatedAt() : LocalDateTime.now());
        s.setUpdatedAt(LocalDateTime.now());
        audScheduleRepo.save(s);
    }

    private void syncShortlistToProjectApplication(
            Long pid,
            ShortlistedProfile sp,
            Map<Long, ActingRequirement> reqByCharId
    ) {
        Long reqId = sp.getCharacter() != null && reqByCharId.containsKey(sp.getCharacter().getId())
                ? reqByCharId.get(sp.getCharacter().getId()).getId()
                : null;
        ProjectApplication pa = (reqId != null
                ? projectAppRepo.findByActingRequirementIdAndArtistId(reqId, sp.getArtist().getId())
                : projectAppRepo.findFirstByProjectIdAndArtistIdOrderByIdDesc(pid, sp.getArtist().getId()))
                .orElseGet(() -> {
                    ProjectApplication npa = new ProjectApplication();
                    npa.setProjectId(pid);
                    npa.setActingRequirementId(reqId);
                    npa.setArtistId(sp.getArtist().getId());
                    npa.setRoleName(sp.getCharacter() != null ? sp.getCharacter().getName() : "Actor");
                    npa.setAppliedAt(LocalDateTime.now());
                    return npa;
                });
        String targetStatus = "SHORTLISTED";
        if ("CONFIRMED".equalsIgnoreCase(sp.getBookingStatus())) targetStatus = "CONFIRMED";
        else if ("OFFER_SENT".equalsIgnoreCase(sp.getBookingStatus())) targetStatus = "OFFER_SENT";
        else if ("OFFER_ACCEPTED".equalsIgnoreCase(sp.getBookingStatus())) targetStatus = "OFFER_ACCEPTED";
        else if ("SELECTED".equalsIgnoreCase(sp.getPhDecision())) targetStatus = "SELECTED";
        else if ("REJECTED".equalsIgnoreCase(sp.getPhDecision())) targetStatus = "REJECTED";
        pa.setStatus(targetStatus);
        if (notBlank(sp.getAuditionVideoUrl())) pa.setAuditionVideoUrl(sp.getAuditionVideoUrl());
        if (notBlank(sp.getCastingNotes())) pa.setInternalComment(sp.getCastingNotes());
        pa.setUpdatedAt(LocalDateTime.now());
        projectAppRepo.save(pa);
    }

    private String mapCallApplicationStatus(String raw) {
        String s = upper(raw);
        if ("DECLINED".equals(s)) return "REJECTED";
        if ("SHORTLISTED_FOR_AUDITION".equals(s)) return "SHORTLISTED";
        return "APPLIED";
    }

    private boolean notBlank(String s) { return s != null && !s.isBlank(); }
    private String upper(String s) { return s == null ? "" : s.trim().toUpperCase(Locale.ROOT); }
}
