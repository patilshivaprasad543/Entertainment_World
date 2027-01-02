package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.service.FileStorageService;
import in.sp.main.service.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class FaceRequestExtendedService {

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<Map<String, Object>>> LIST_MAP_TYPE = new TypeReference<>() {};

    private final FaceRequestRepository faceRequestRepo;
    private final CastingCharacterRepository charRepo;
    private final CastingCallPostRepository castingCallRepo;
    private final AuditionInviteRepository inviteRepo;
    private final AuditionRepository auditionRepo;
    private final CastingCallApplicationRepository applicationRepo;
    private final ShortlistedProfileRepository shortlistRepo;
    private final ProductionConfirmationRepository confirmationRepo;
    private final BookingOfferRepository bookingOfferRepo;
    private final ActorPaymentRepository actorPaymentRepo;
    private final ArtistProfileRepository artistRepo;
    private final CastingCompanyRepository companyRepo;
    private final ProductionHouseVerificationService phVerificationService;
    private final FaceRequestMessagingService messagingService;
    private final NotificationService companyNotifService;
    private final FileStorageService fileStorageService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private FaceRequestCastingProjectSyncService projectSyncService;

    public FaceRequestExtendedService(
            FaceRequestRepository faceRequestRepo,
            CastingCharacterRepository charRepo,
            CastingCallPostRepository castingCallRepo,
            AuditionInviteRepository inviteRepo,
            AuditionRepository auditionRepo,
            CastingCallApplicationRepository applicationRepo,
            ShortlistedProfileRepository shortlistRepo,
            ProductionConfirmationRepository confirmationRepo,
            BookingOfferRepository bookingOfferRepo,
            ActorPaymentRepository actorPaymentRepo,
            ArtistProfileRepository artistRepo,
            CastingCompanyRepository companyRepo,
            ProductionHouseVerificationService phVerificationService,
            FaceRequestMessagingService messagingService,
            NotificationService companyNotifService,
            FileStorageService fileStorageService
    ) {
        this.faceRequestRepo = faceRequestRepo;
        this.charRepo = charRepo;
        this.castingCallRepo = castingCallRepo;
        this.inviteRepo = inviteRepo;
        this.auditionRepo = auditionRepo;
        this.applicationRepo = applicationRepo;
        this.shortlistRepo = shortlistRepo;
        this.confirmationRepo = confirmationRepo;
        this.bookingOfferRepo = bookingOfferRepo;
        this.actorPaymentRepo = actorPaymentRepo;
        this.artistRepo = artistRepo;
        this.companyRepo = companyRepo;
        this.phVerificationService = phVerificationService;
        this.messagingService = messagingService;
        this.companyNotifService = companyNotifService;
        this.fileStorageService = fileStorageService;
    }

    // ==================== CASTING CALL POSTS (CC + PUBLIC) ====================

    @Transactional
    public Map<String, Object> createOrUpdateCastingCallPost(
            CastingCompany cc, Long requestId, Map<String, Object> body
    ) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        String frSt = upper(fr.getStatus());
        if ("SENT".equals(frSt) || "REJECTED".equals(frSt) || "CANCELLED".equals(frSt)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Accept the Face Request before creating a Casting Call post.");
        }

        CastingCallPost post = castingCallRepo.findFirstByFaceRequestIdOrderByIdDesc(fr.getId())
                .orElseGet(() -> {
                    CastingCallPost p = new CastingCallPost();
                    p.setFaceRequest(fr);
                    p.setCastingCompany(cc);
                    p.setProductionHouse(fr.getProductionHouse());
                    p.setPostCode("CC-" + fr.getId() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT));
                    p.setStatus("DRAFT");
                    return p;
                });

        String title = str(body != null ? body.get("title") : null);
        post.setTitle(notBlank(title) ? title.trim() : fr.getProjectName());
        String pType = str(body != null ? body.get("projectType") : null);
        post.setProjectType(notBlank(pType) ? pType.trim() : fr.getProjectType());
        String syn = str(body != null ? body.get("synopsis") : null);
        post.setSynopsis(notBlank(syn) ? syn.trim() : fr.getSynopsis());
        String lang = str(body != null ? body.get("language") : null);
        post.setLanguage(notBlank(lang) ? lang.trim() : fr.getLanguage());
        String shootLoc = str(body != null ? body.get("shootLocation") : null);
        post.setShootLocation(notBlank(shootLoc) ? shootLoc.trim() : fr.getShootLocation());
        String audLoc = str(body != null ? body.get("auditionLocation") : null);
        post.setAuditionLocation(notBlank(audLoc) ? audLoc.trim()
                : (notBlank(fr.getShootLocation()) ? fr.getShootLocation() : cc.getCity()));
        LocalDate aStart = parseDateOrNull(str(body != null ? body.get("auditionStartDate") : null));
        LocalDate aEnd = parseDateOrNull(str(body != null ? body.get("auditionEndDate") : null));
        post.setAuditionStartDate(aStart != null ? aStart : fr.getAuditionStartDate());
        post.setAuditionEndDate(aEnd != null ? aEnd : fr.getAuditionEndDate());

        // Strictly strip confidential budgetPerActor & budgetNote + PRIVATE reference files!
        List<Map<String, Object>> publicChars = charRepo.findByFaceRequestIdOrderByIdAsc(fr.getId()).stream().map(ch -> {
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
            return cm;
        }).toList();
        post.setCharactersPublicJson(toJsonSafe(publicChars));
        post.setPublicMediaJson(toJsonSafe(extractPublicReferenceMedia(fr.getReferenceFilesJson())));

        String requestedStatus = upper(str(body != null ? body.get("status") : null));
        boolean publishNow = Boolean.parseBoolean(str(body != null ? body.get("publishNow") : null))
                || "LIVE".equals(requestedStatus);
        if (publishNow) {
            post.setStatus("LIVE");
            if (post.getPublishedAt() == null) post.setPublishedAt(LocalDateTime.now());
            post.setClosedAt(null);
            advanceFaceRequestOnCastingCallLive(fr);
        } else if (Set.of("DRAFT", "PAUSED", "CLOSED").contains(requestedStatus)) {
            post.setStatus(requestedStatus);
            if ("CLOSED".equals(requestedStatus) && post.getClosedAt() == null) {
                post.setClosedAt(LocalDateTime.now());
            }
        }
        post.setUpdatedAt(LocalDateTime.now());
        post = castingCallRepo.save(post);
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
            post = castingCallRepo.findById(post.getId()).orElse(post);
        }

        if ("LIVE".equalsIgnoreCase(post.getStatus())) {
            messagingService.postSystemMessage(fr,
                    cc.getCompanyName() + " published Public Casting Call '" + post.getTitle() + "' (" + post.getPostCode() + ").");
            phVerificationService.notifyProductionHouse(
                    fr.getProductionHouse(),
                    "Casting Call Live: " + post.getTitle(),
                    cc.getCompanyName() + " published your Casting Call on their public board (zero fee policy).",
                    "CASTING_CALL_LIVE",
                    fr.getId()
            );
        }
        return toCastingCallPublicMap(post, false);
    }

    @Transactional
    public Map<String, Object> changeCastingCallStatus(CastingCompany cc, Long requestId, String statusRaw) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        CastingCallPost post = castingCallRepo.findFirstByFaceRequestIdOrderByIdDesc(fr.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Create the Casting Call post first."));
        String next = upper(statusRaw);
        if (!Set.of("LIVE", "PAUSED", "CLOSED", "DRAFT").contains(next)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be LIVE, PAUSED, CLOSED, or DRAFT.");
        }
        post.setStatus(next);
        if ("LIVE".equals(next)) {
            if (post.getPublishedAt() == null) post.setPublishedAt(LocalDateTime.now());
            post.setClosedAt(null);
            advanceFaceRequestOnCastingCallLive(fr);
            messagingService.postSystemMessage(fr, cc.getCompanyName() + " published Casting Call '" + post.getTitle() + "' LIVE.");
            phVerificationService.notifyProductionHouse(
                    fr.getProductionHouse(),
                    "Casting Call Live: " + post.getTitle(),
                    cc.getCompanyName() + " made your Casting Call LIVE.",
                    "CASTING_CALL_LIVE",
                    fr.getId()
            );
        } else if ("CLOSED".equals(next)) {
            post.setClosedAt(LocalDateTime.now());
            messagingService.postSystemMessage(fr, cc.getCompanyName() + " closed public Casting Call '" + post.getTitle() + "'.");
        } else if ("PAUSED".equals(next)) {
            messagingService.postSystemMessage(fr, cc.getCompanyName() + " paused public Casting Call '" + post.getTitle() + "'.");
        }
        post.setUpdatedAt(LocalDateTime.now());
        post = castingCallRepo.save(post);
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }
        return toCastingCallPublicMap(post, false);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPublicCastingCalls(Long companyId, String workType, String language, String q) {
        List<CastingCallPost> posts = companyId != null
                ? castingCallRepo.findByCastingCompanyIdAndStatusIgnoreCaseOrderByPublishedAtDescIdDesc(companyId, "LIVE")
                : castingCallRepo.findByStatusIgnoreCaseOrderByPublishedAtDescIdDesc("LIVE");

        String wt = safeLower(workType);
        String lang = safeLower(language);
        String needle = safeLower(q);

        return posts.stream()
                .filter(p -> wt.isEmpty() || "all".equals(wt) || safeLower(p.getProjectType()).contains(wt))
                .filter(p -> lang.isEmpty() || "all".equals(lang) || safeLower(p.getLanguage()).contains(lang)
                        || safeLower(p.getCharactersPublicJson()).contains(lang))
                .filter(p -> needle.isEmpty() || safeLower(p.getTitle()).contains(needle)
                        || safeLower(p.getSynopsis()).contains(needle)
                        || safeLower(p.getCastingCompany().getCompanyName()).contains(needle)
                        || safeLower(p.getProductionHouse().getCompanyName()).contains(needle)
                        || safeLower(p.getAuditionLocation()).contains(needle)
                        || safeLower(p.getCharactersPublicJson()).contains(needle))
                .map(p -> toCastingCallPublicMap(p, true))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPublicCastingCallDetail(Long postId) {
        CastingCallPost post = castingCallRepo.findById(postId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting Call not found."));
        return toCastingCallPublicMap(post, true);
    }

    // ==================== PROFESSIONAL APPLICATIONS ====================

    @Transactional
    public Map<String, Object> applyToCastingCall(
            UserAccount actorUser, Long postId, Long characterId, String coverMessage
    ) {
        ArtistProfile artist = requireApprovedActorProfile(actorUser);
        CastingCallPost post = castingCallRepo.findById(postId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting Call post not found."));
        if (!"LIVE".equalsIgnoreCase(post.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Applications are closed for this Casting Call (status: " + post.getStatus() + ").");
        }
        FaceRequest fr = post.getFaceRequest();
        if ("CANCELLED".equalsIgnoreCase(fr.getStatus()) || "COMPLETED".equalsIgnoreCase(fr.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This project is already " + fr.getStatus() + ".");
        }

        CastingCharacter ch = null;
        if (characterId != null) {
            ch = charRepo.findByIdAndFaceRequestId(characterId, fr.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Character does not belong to this Casting Call."));
            Optional<CastingCallApplication> dup = applicationRepo
                    .findFirstByCastingCallPostIdAndCharacterIdAndArtistId(post.getId(), ch.getId(), artist.getId());
            if (dup.isPresent()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already applied for '" + ch.getName() + "'.");
            }
        } else {
            Optional<CastingCallApplication> dup = applicationRepo.findFirstByCastingCallPostIdAndArtistId(post.getId(), artist.getId());
            if (dup.isPresent()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already applied to this Casting Call.");
            }
        }

        CastingCallApplication app = new CastingCallApplication();
        app.setCastingCallPost(post);
        app.setFaceRequest(fr);
        app.setCharacter(ch);
        app.setArtist(artist);
        app.setCoverMessage(trimOrNull(coverMessage));
        app.setPhotoUrlSnapshot(artist.getAvatarUrl());
        app.setShowreelUrlSnapshot(notBlank(artist.getPortfolioUrl()) ? artist.getPortfolioUrl() : artist.getVideoUrl());
        app.setStatus("APPLIED");
        app.setAppliedAt(LocalDateTime.now());
        app = applicationRepo.save(app);
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }

        companyNotifService.notifyCompany(
                fr.getCastingCompany().getId(),
                fr.getCastingCompany().getCompanyEmail(),
                "New Casting Application: " + post.getTitle(),
                artist.getFullName() + " applied" + (ch != null ? " for '" + ch.getName() + "'" : "") + " via your Casting Call."
        );
        return toApplicationMap(app, true);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listApplicationsForRequest(CastingCompany cc, Long requestId) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        return applicationRepo.findByFaceRequestIdOrderByAppliedAtDescIdDesc(fr.getId()).stream()
                .map(a -> toApplicationMap(a, false))
                .toList();
    }

    @Transactional
    public Map<String, Object> reviewApplication(
            CastingCompany cc, Long requestId, Long appId, Map<String, Object> body
    ) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        CastingCallApplication app = applicationRepo.findByIdAndFaceRequestId(appId, fr.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));

        String action = upper(str(body != null ? body.get("action") : null));
        String notes = trimOrNull(str(body != null ? body.get("notes") : null));
        app.setCastingNotes(notes);
        app.setReviewedAt(LocalDateTime.now());

        if ("SHORTLIST".equals(action) || "SHORTLIST_FOR_AUDITION".equals(action) || "ACCEPT".equals(action)) {
            app.setStatus("SHORTLISTED_FOR_AUDITION");
            CastingCharacter ch = app.getCharacter();
            if (ch == null) {
                Long charId = parseLongOrNull(body != null ? body.get("characterId") : null);
                ch = charId != null
                        ? charRepo.findByIdAndFaceRequestId(charId, fr.getId()).orElse(null)
                        : charRepo.findByFaceRequestIdOrderByIdAsc(fr.getId()).stream().findFirst().orElse(null);
            }
            if (ch == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Face Request has no character to schedule audition.");
            }
            String mode = upper(str(body != null ? body.get("auditionMode") : null));
            if (!"IN_PERSON".equals(mode) && !"SELF_TAPE".equals(mode)) mode = "SELF_TAPE";
            LocalDate schedDate = parseDateOrNull(str(body != null ? body.get("scheduledDate") : null));
            if (schedDate == null) schedDate = fr.getAuditionStartDate() != null ? fr.getAuditionStartDate() : LocalDate.now().plusDays(2);
            String schedTime = notBlank(str(body != null ? body.get("scheduledTime") : null))
                    ? str(body.get("scheduledTime")).trim() : "11:00 AM";

            Map<String, Object> invitePayload = new LinkedHashMap<>();
            invitePayload.put("characterId", ch.getId());
            invitePayload.put("artistId", app.getArtist().getId());
            invitePayload.put("auditionMode", mode);
            invitePayload.put("scheduledDate", schedDate.toString());
            invitePayload.put("scheduledTime", schedTime);
            invitePayload.put("inviteMessage", notes != null ? notes : "Shortlisted from Casting Call application! Please complete your audition.");
            invitePayload.put("applicationId", app.getId());
            Map<String, Object> invRes = createSingleInviteAndAudition(cc, fr, ch, app.getArtist(), invitePayload);
            app.setLinkedAuditionId(parseLongOrNull(invRes.get("auditionId")));
        } else if ("DECLINE".equals(action) || "REJECT".equals(action)) {
            app.setStatus("DECLINED");
            companyNotifService.notifyActor(
                    app.getArtist(),
                    "Application Update: " + fr.getProjectName(),
                    cc.getCompanyName() + " updated your Casting Call application status: Declined.",
                    "CASTING_APP_DECLINED",
                    fr.getId()
            );
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action must be SHORTLIST_FOR_AUDITION or DECLINE.");
        }
        app = applicationRepo.save(app);
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }
        return toApplicationMap(app, false);
    }

    // ==================== MULTI-SELECT AUDITION INVITES + ACTOR RESPONSE ====================

    @Transactional
    public List<Map<String, Object>> inviteMultipleActors(
            CastingCompany cc, Long requestId, Map<String, Object> body
    ) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        String frSt = upper(fr.getStatus());
        if ("SENT".equals(frSt) || "REJECTED".equals(frSt) || "CANCELLED".equals(frSt)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Accept the Face Request before inviting actors.");
        }
        Long charId = parseLongOrNull(body != null ? body.get("characterId") : null);
        if (charId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "characterId is required.");
        CastingCharacter ch = charRepo.findByIdAndFaceRequestId(charId, fr.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Character not found."));

        List<Long> artistIds = new ArrayList<>();
        Object rawIds = body.get("artistIds");
        if (rawIds instanceof Collection<?> col) {
            for (Object o : col) {
                Long aid = parseLongOrNull(o);
                if (aid != null && !artistIds.contains(aid)) artistIds.add(aid);
            }
        }
        Long singleAid = parseLongOrNull(body.get("artistId"));
        if (singleAid != null && !artistIds.contains(singleAid)) artistIds.add(singleAid);
        if (artistIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one professional to invite.");
        }

        List<Map<String, Object>> created = new ArrayList<>();
        for (Long aid : artistIds) {
            ArtistProfile artist = artistRepo.findById(aid)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Artist #" + aid + " not found."));
            created.add(createSingleInviteAndAudition(cc, fr, ch, artist, body));
        }
        return created;
    }

    private Map<String, Object> createSingleInviteAndAudition(
            CastingCompany cc, FaceRequest fr, CastingCharacter ch, ArtistProfile artist, Map<String, Object> body
    ) {
        String mode = upper(str(body.get("auditionMode")));
        if (!"IN_PERSON".equals(mode) && !"SELF_TAPE".equals(mode)) {
            mode = "ONLINE".equals(mode) ? "SELF_TAPE" : ("OFFLINE".equals(mode) ? "IN_PERSON" : "SELF_TAPE");
        }
        LocalDate schedDate = parseDateOrNull(str(body.get("scheduledDate")));
        if (schedDate == null) schedDate = fr.getAuditionStartDate() != null ? fr.getAuditionStartDate() : LocalDate.now().plusDays(2);
        String schedTime = notBlank(str(body.get("scheduledTime"))) ? str(body.get("scheduledTime")).trim() : "11:00 AM";
        String instr = notBlank(str(body.get("locationOrInstructions")))
                ? str(body.get("locationOrInstructions")).trim()
                : ("SELF_TAPE".equals(mode) ? "Upload self-tape video (Free — zero actor fee)" : cc.getCompanyAddress());

        String briefSnapshot = fr.getProjectName() + " (" + fr.getProjectType() + ") — Role: " + ch.getName()
                + " (" + ch.getGender() + ", " + ch.getAgeMin() + "-" + ch.getAgeMax() + " yrs, "
                + nonBlank(ch.getLanguage(), fr.getLanguage()) + ")"
                + (notBlank(ch.getRoleDescription()) ? ". " + ch.getRoleDescription() : "");

        AuditionInvite inv = inviteRepo.findFirstByFaceRequestIdAndCharacterIdAndArtistId(fr.getId(), ch.getId(), artist.getId())
                .orElseGet(AuditionInvite::new);
        inv.setFaceRequest(fr);
        inv.setCharacter(ch);
        inv.setCastingCompany(cc);
        inv.setArtist(artist);
        inv.setAuditionMode(mode);
        inv.setScheduledDate(schedDate);
        inv.setScheduledTime(schedTime);
        inv.setLocationOrInstructions(instr);
        inv.setInviteMessage(trimOrNull(str(body.get("inviteMessage"))));
        inv.setCharacterBriefSnapshot(briefSnapshot);
        if (inv.getId() == null) {
            inv.setStatus("INVITED");
            inv.setCreatedAt(LocalDateTime.now());
        }
        inv.setUpdatedAt(LocalDateTime.now());
        inv = inviteRepo.save(inv);

        Audition au = inv.getAuditionId() != null
                ? auditionRepo.findById(inv.getAuditionId()).orElse(null)
                : auditionRepo.findFirstByCharacterIdAndArtistIdOrderByIdDesc(ch.getId(), artist.getId()).orElse(null);
        if (au == null) au = new Audition();
        au.setFaceRequest(fr);
        au.setCharacter(ch);
        au.setArtist(artist);
        au.setAuditionMode(mode);
        au.setScheduledDate(schedDate);
        au.setScheduledTime(schedTime);
        au.setLocationOrInstructions(instr);
        if (au.getId() == null) au.setStatus("INVITED");
        au.setAuditionInviteId(inv.getId());
        au.setApplicationId(parseLongOrNull(body.get("applicationId")));
        au.setUpdatedAt(LocalDateTime.now());
        au = auditionRepo.save(au);

        inv.setAuditionId(au.getId());
        inv = inviteRepo.save(inv);

        if ("ACCEPTED".equalsIgnoreCase(fr.getStatus()) || "CASTING_CALL_LIVE".equalsIgnoreCase(fr.getStatus())) {
            fr.setStatus("AUDITIONS_IN_PROGRESS");
            if (fr.getAuditionsStartedAt() == null) fr.setAuditionsStartedAt(LocalDateTime.now());
            fr.setUpdatedAt(LocalDateTime.now());
            faceRequestRepo.save(fr);
            messagingService.postSystemMessage(fr, cc.getCompanyName() + " started auditions for '" + fr.getProjectName() + "'.");
            phVerificationService.notifyProductionHouse(
                    fr.getProductionHouse(),
                    "Auditions In Progress: " + fr.getProjectName(),
                    cc.getCompanyName() + " invited actors to audition for '" + ch.getName() + "'.",
                    "FACE_REQUEST_AUDITIONS",
                    fr.getId()
            );
        }

        companyNotifService.notifyActor(
                artist,
                "Audition Invite: " + fr.getProjectName() + " (" + ch.getName() + ")",
                cc.getCompanyName() + " invited you for '" + ch.getName() + "' (" + mode.replace('_', ' ')
                        + ") on " + schedDate + " at " + schedTime + ". Zero actor fee.",
                "FACE_REQUEST_AUDITION",
                inv.getId()
        );
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }

        return toInviteMap(inv);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listInvitesForRequest(CastingCompany cc, Long requestId) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        return inviteRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId()).stream()
                .map(this::toInviteMap).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getActorFaceWorkspace(UserAccount actorUser) {
        List<Long> artistIds = findArtistIds(actorUser);
        if (artistIds.isEmpty()) {
            return Map.of("invites", List.of(), "applications", List.of(), "bookingOffers", List.of(), "auditions", List.of());
        }
        List<Map<String, Object>> invites = inviteRepo.findByArtistIdInOrderByCreatedAtDescIdDesc(artistIds)
                .stream().map(this::toInviteMap).toList();
        List<Map<String, Object>> apps = applicationRepo.findByArtistIdInOrderByAppliedAtDescIdDesc(artistIds)
                .stream().map(a -> toApplicationMap(a, true)).toList();
        List<Map<String, Object>> offers = bookingOfferRepo.findByArtistIdInOrderBySentAtDescIdDesc(artistIds)
                .stream().map(this::toBookingOfferMap).toList();
        List<Map<String, Object>> auditions = auditionRepo.findByArtistIdInOrderByCreatedAtDescIdDesc(artistIds)
                .stream().map(this::toActorAuditionMap).toList();

        return Map.of(
                "invites", invites,
                "applications", apps,
                "bookingOffers", offers,
                "auditions", auditions
        );
    }

    @Transactional
    public Map<String, Object> respondToAuditionInvite(
            UserAccount actorUser, Long inviteId, String actionRaw, String reason, String selfTapeUrl, MultipartFile selfTapeFile
    ) {
        List<Long> artistIds = findArtistIds(actorUser);
        if (artistIds.isEmpty()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Actor profile not found.");
        AuditionInvite inv = inviteRepo.findByIdAndArtistIdIn(inviteId, artistIds)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audition invite not found."));

        String action = upper(actionRaw);
        boolean accept = "ACCEPT".equals(action) || "ACCEPTED".equals(action);
        boolean decline = "DECLINE".equals(action) || "DECLINED".equals(action);
        if (!accept && !decline) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action must be ACCEPT or DECLINE.");
        }

        if (selfTapeFile != null && !selfTapeFile.isEmpty()) {
            inv.setSelfTapeVideoUrl(fileStorageService.store(selfTapeFile, "reels"));
        } else if (notBlank(selfTapeUrl)) {
            inv.setSelfTapeVideoUrl(selfTapeUrl.trim());
        }

        inv.setStatus(accept ? "ACCEPTED" : "DECLINED");
        inv.setDeclineReason(decline ? trimOrNull(reason) : null);
        inv.setRespondedAt(LocalDateTime.now());
        inv.setUpdatedAt(LocalDateTime.now());
        inv = inviteRepo.save(inv);

        if (inv.getAuditionId() != null) {
            Audition au = auditionRepo.findById(inv.getAuditionId()).orElse(null);
            if (au != null) {
                if (accept) {
                    if (notBlank(inv.getSelfTapeVideoUrl())) {
                        au.setSelfTapeVideoUrl(inv.getSelfTapeVideoUrl());
                        au.setStatus("SUBMITTED");
                    }
                    au.setActorResponseNote(trimOrNull(reason));
                } else {
                    au.setStatus("NO_SHOW");
                    au.setActorResponseNote(trimOrNull(reason));
                }
                au.setUpdatedAt(LocalDateTime.now());
                auditionRepo.save(au);
            }
        }

        FaceRequest fr = inv.getFaceRequest();
        companyNotifService.notifyCompany(
                inv.getCastingCompany().getId(),
                inv.getCastingCompany().getCompanyEmail(),
                "Audition Invite " + inv.getStatus() + ": " + inv.getArtist().getFullName(),
                inv.getArtist().getFullName() + " responded " + inv.getStatus() + " for '" + inv.getCharacter().getName()
                        + "' on '" + fr.getProjectName() + "'."
        );
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }
        return toInviteMap(inv);
    }

    // ==================== PRODUCTION CONFIRMATION & BOOKING OFFERS ====================

    @Transactional
    public Map<String, Object> sendConfirmedListToCastingCompany(
            UserAccount phUser, Long requestId, Map<String, Object> body
    ) {
        ProductionHouse ph = phVerificationService.requireApprovedProductionHouse(phUser);
        FaceRequest fr = faceRequestRepo.findByIdAndProductionHouseId(requestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        String frSt = upper(fr.getStatus());
        if ("CANCELLED".equals(frSt) || "REJECTED".equals(frSt)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot confirm cast for a cancelled/rejected request.");
        }

        List<Long> explicitIds = new ArrayList<>();
        if (body != null && body.get("shortlistIds") instanceof Collection<?> col) {
            for (Object o : col) {
                Long id = parseLongOrNull(o);
                if (id != null) explicitIds.add(id);
            }
        }

        List<ShortlistedProfile> shared = shortlistRepo
                .findByFaceRequestIdAndSharedWithProductionHouseTrueOrderBySharedAtDescIdDesc(fr.getId());
        if (!explicitIds.isEmpty()) {
            for (ShortlistedProfile sp : shared) {
                if (explicitIds.contains(sp.getId()) && !"SELECTED".equalsIgnoreCase(sp.getPhDecision())) {
                    sp.setPhDecision("SELECTED");
                    sp.setDecidedAt(LocalDateTime.now());
                    shortlistRepo.save(sp);
                }
            }
        }

        List<ShortlistedProfile> selected = shared.stream()
                .filter(sp -> "SELECTED".equalsIgnoreCase(sp.getPhDecision()))
                .toList();
        if (selected.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Mark at least one shared profile as Confirm / Select before sending Confirmed Actors List.");
        }

        String note = body != null ? trimOrNull(str(body.get("notes"))) : null;
        LocalDateTime now = LocalDateTime.now();
        List<Map<String, Object>> confList = new ArrayList<>();
        for (ShortlistedProfile sp : selected) {
            sp.setConfirmationSent(true);
            shortlistRepo.save(sp);

            ProductionConfirmation conf = confirmationRepo
                    .findFirstByFaceRequestIdAndShortlistedProfileId(fr.getId(), sp.getId())
                    .orElseGet(ProductionConfirmation::new);
            conf.setFaceRequest(fr);
            conf.setShortlistedProfile(sp);
            conf.setCharacter(sp.getCharacter());
            conf.setArtist(sp.getArtist());
            conf.setConfirmedAdvanceAmount(sp.getAgreedAdvanceAmount() != null
                    ? sp.getAgreedAdvanceAmount() : sp.getCharacter().getBudgetPerActor());
            conf.setNotes(note != null ? note : sp.getPhNotes());
            if (conf.getId() == null) conf.setStatus("CONFIRMED");
            conf.setSentToCastingAt(now);
            conf = confirmationRepo.save(conf);
            confList.add(toConfirmationMap(conf));
        }

        if (!Set.of("BOOKING_IN_PROGRESS", "COMPLETED").contains(frSt)) {
            fr.setStatus("CONFIRMATION_SENT");
        }
        fr.setConfirmationSentAt(now);
        fr.setUpdatedAt(now);
        faceRequestRepo.save(fr);
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }

        messagingService.postSystemMessage(fr,
                "Confirmed list received from " + ph.getCompanyName() + " (" + selected.size() + " confirmed actor(s)).");
        companyNotifService.notifyCompany(
                fr.getCastingCompany().getId(),
                fr.getCastingCompany().getCompanyEmail(),
                "Confirmed Actors List Received: " + fr.getProjectName(),
                ph.getCompanyName() + " sent " + selected.size() + " confirmed candidate(s). You can now send Booking Offers."
        );
        return Map.of(
                "faceRequestId", fr.getId(),
                "status", fr.getStatus(),
                "confirmations", confList
        );
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listConfirmationsForRequest(CastingCompany cc, Long requestId) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        return confirmationRepo.findByFaceRequestIdOrderByIdDesc(fr.getId()).stream()
                .map(this::toConfirmationMap).toList();
    }

    @Transactional
    public Map<String, Object> sendBookingOffer(CastingCompany cc, Long requestId, Map<String, Object> body) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        if ("CANCELLED".equalsIgnoreCase(fr.getStatus()) || "REJECTED".equalsIgnoreCase(fr.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot send booking offers on a cancelled/rejected request.");
        }

        Long spId = parseLongOrNull(body != null ? body.get("shortlistedProfileId") : null);
        if (spId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "shortlistedProfileId is required.");
        }
        ShortlistedProfile sp = shortlistRepo.findByIdAndFaceRequestId(spId, fr.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shortlisted profile not found."));

        // STRICT SERVER GUARD: Only actors confirmed by Production Company can receive a Booking Offer!
        ProductionConfirmation conf = confirmationRepo.findFirstByFaceRequestIdAndShortlistedProfileId(fr.getId(), sp.getId())
                .orElse(null);
        boolean phConfirmed = "SELECTED".equalsIgnoreCase(sp.getPhDecision())
                && (conf != null || sp.isConfirmationSent());
        if (!phConfirmed || conf == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Blocked: Booking Offers can ONLY be sent to candidates in Production Company's Confirmed list.");
        }

        BigDecimal totalFee = parseDecimalOrNull(body.get("totalFeeAmount"));
        if (totalFee == null) totalFee = sp.getCharacter().getBudgetPerActor();
        if (totalFee == null || totalFee.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid totalFeeAmount (> 0) is required.");
        }
        BigDecimal advAmount = parseDecimalOrNull(body.get("advanceAmount"));
        if (advAmount == null) {
            advAmount = sp.getAgreedAdvanceAmount() != null ? sp.getAgreedAdvanceAmount() : totalFee;
        }
        if (advAmount.compareTo(BigDecimal.ZERO) <= 0 || advAmount.compareTo(totalFee) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "advanceAmount must be > 0 and <= totalFeeAmount.");
        }

        LocalDate sStart = parseDateOrNull(str(body.get("shootStartDate")));
        LocalDate sEnd = parseDateOrNull(str(body.get("shootEndDate")));
        if (sStart == null) sStart = fr.getShootStartDate();
        if (sEnd == null) sEnd = fr.getShootEndDate();
        String roleName = notBlank(str(body.get("roleName"))) ? str(body.get("roleName")).trim() : sp.getCharacter().getName();
        String termsNote = trimOrNull(str(body.get("termsNote")));

        BookingOffer offer = bookingOfferRepo.findFirstByShortlistedProfileIdOrderByIdDesc(sp.getId())
                .orElseGet(BookingOffer::new);
        offer.setFaceRequest(fr);
        offer.setShortlistedProfile(sp);
        offer.setConfirmation(conf);
        offer.setCharacter(sp.getCharacter());
        offer.setCastingCompany(cc);
        offer.setArtist(sp.getArtist());
        offer.setRoleName(roleName);
        offer.setShootStartDate(sStart);
        offer.setShootEndDate(sEnd);
        offer.setTotalFeeAmount(totalFee.setScale(2, RoundingMode.HALF_UP));
        offer.setAdvanceAmount(advAmount.setScale(2, RoundingMode.HALF_UP));
        offer.setTermsNote(termsNote);
        offer.setStatus("OFFER_SENT");
        offer.setSentAt(LocalDateTime.now());
        offer = bookingOfferRepo.save(offer);

        sp.setTotalFeeAmount(offer.getTotalFeeAmount());
        sp.setAgreedAdvanceAmount(offer.getAdvanceAmount());
        sp.setBookingStatus("OFFER_SENT");
        sp.setBookingOfferedAt(offer.getSentAt());
        shortlistRepo.save(sp);

        conf.setStatus("OFFER_SENT");
        conf.setConfirmedAdvanceAmount(offer.getAdvanceAmount());
        confirmationRepo.save(conf);

        if (!"COMPLETED".equalsIgnoreCase(fr.getStatus())) {
            fr.setStatus("BOOKING_IN_PROGRESS");
            if (fr.getBookingStartedAt() == null) fr.setBookingStartedAt(LocalDateTime.now());
            fr.setUpdatedAt(LocalDateTime.now());
            faceRequestRepo.save(fr);
        }
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }

        messagingService.postSystemMessage(fr,
                cc.getCompanyName() + " sent Booking Offer to " + sp.getArtist().getFullName() + " for '" + roleName
                        + "' (Fee INR " + offer.getTotalFeeAmount() + ", Advance INR " + offer.getAdvanceAmount() + ").");
        phVerificationService.notifyProductionHouse(
                fr.getProductionHouse(),
                "Booking Offer Sent: " + roleName,
                cc.getCompanyName() + " sent a Booking Offer for '" + roleName + "' (" + sp.getArtist().getFullName() + ").",
                "BOOKING_IN_PROGRESS",
                fr.getId()
        );
        companyNotifService.notifyActor(
                sp.getArtist(),
                "Booking Offer: " + fr.getProjectName() + " — " + roleName,
                cc.getCompanyName() + " sent you a Booking Offer! Fee: INR " + offer.getTotalFeeAmount()
                        + ", Advance: INR " + offer.getAdvanceAmount() + ". Respond in My Payments & Bookings.",
                "FACE_REQUEST_BOOKING_OFFER",
                offer.getId()
        );

        return toBookingOfferMap(offer);
    }

    @Transactional
    public Map<String, Object> respondToBookingOffer(
            UserAccount actorUser, Long offerId, String actionRaw, String note
    ) {
        List<Long> artistIds = findArtistIds(actorUser);
        if (artistIds.isEmpty()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Actor profile not found.");
        BookingOffer offer = bookingOfferRepo.findByIdAndArtistIdIn(offerId, artistIds)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking offer not found."));

        String action = upper(actionRaw);
        boolean accept = "ACCEPT".equals(action) || "ACCEPTED".equals(action);
        boolean decline = "DECLINE".equals(action) || "DECLINED".equals(action);
        if (!accept && !decline) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action must be ACCEPT or DECLINE.");
        }

        LocalDateTime now = LocalDateTime.now();
        offer.setRespondedAt(now);
        offer.setActorResponseNote(trimOrNull(note));

        ShortlistedProfile sp = offer.getShortlistedProfile();
        sp.setActorRespondedAt(now);
        sp.setActorNote(trimOrNull(note));

        ProductionConfirmation conf = offer.getConfirmation();
        if (accept) {
            ActorPayment ap = actorPaymentRepo.findByShortlistedProfileId(sp.getId()).orElse(null);
            boolean paid = ap != null && ("PAID".equalsIgnoreCase(ap.getStatus()) || "RECEIVED_BY_ACTOR".equalsIgnoreCase(ap.getStatus()));
            offer.setStatus(paid ? "CONFIRMED" : "ACCEPTED");
            if (paid) offer.setConfirmedAt(now);
            sp.setBookingStatus(paid ? "CONFIRMED" : "OFFER_ACCEPTED");
            conf.setStatus("OFFER_ACCEPTED");
        } else {
            offer.setStatus("DECLINED");
            sp.setBookingStatus("OFFER_DECLINED");
            conf.setStatus("OFFER_DECLINED");
        }
        bookingOfferRepo.save(offer);
        shortlistRepo.save(sp);
        confirmationRepo.save(conf);

        FaceRequest fr = offer.getFaceRequest();
        if (projectSyncService != null) {
            projectSyncService.ensureProjectForAcceptedFaceRequest(fr);
        }
        messagingService.postSystemMessage(fr,
                offer.getArtist().getFullName() + (accept ? " accepted" : " declined")
                        + " Booking Offer for '" + offer.getRoleName() + "'.");
        companyNotifService.notifyCompany(
                fr.getCastingCompany().getId(),
                fr.getCastingCompany().getCompanyEmail(),
                "Booking Offer " + offer.getStatus() + ": " + offer.getArtist().getFullName(),
                offer.getArtist().getFullName() + " " + (accept ? "accepted" : "declined")
                        + " the Booking Offer for '" + offer.getRoleName() + "'."
        );
        phVerificationService.notifyProductionHouse(
                fr.getProductionHouse(),
                "Actor Booking Update: " + fr.getProjectName(),
                offer.getArtist().getFullName() + " (" + offer.getRoleName() + ") -> " + offer.getStatus(),
                "BOOKING_OFFER_RESPONSE",
                fr.getId()
        );
        return toBookingOfferMap(offer);
    }

    // ==================== MAPPERS & GUARDS ====================

    private void advanceFaceRequestOnCastingCallLive(FaceRequest fr) {
        String st = upper(fr.getStatus());
        if ("ACCEPTED".equals(st)) {
            fr.setStatus("CASTING_CALL_LIVE");
        }
        if (fr.getCastingCallPublishedAt() == null) fr.setCastingCallPublishedAt(LocalDateTime.now());
        fr.setUpdatedAt(LocalDateTime.now());
        faceRequestRepo.save(fr);
    }

    private ArtistProfile requireApprovedActorProfile(UserAccount user) {
        if (user == null || user.getEmail() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in as an approved professional.");
        }
        if (user.isSuspended()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account is currently suspended.");
        }
        List<ArtistProfile> profiles = artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(user.getEmail().trim());
        ArtistProfile artist = profiles.isEmpty() ? null : profiles.get(0);
        if (artist == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Complete your Professional profile before applying.");
        }
        boolean userApproved = user.getVerificationStatus() == VerificationStatus.APPROVED;
        boolean profileApproved = artist.isProfileVerified() || "Verified".equalsIgnoreCase(artist.getVerificationStatus());
        if (!userApproved && !profileApproved) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only Admin-approved Professionals can apply to public Casting Calls.");
        }
        return artist;
    }

    private List<Map<String, Object>> extractPublicReferenceMedia(String refJson) {
        if (refJson == null || refJson.isBlank()) return List.of();
        List<Map<String, Object>> out = new ArrayList<>();
        try {
            List<Object> raw = JSON.readValue(refJson, new TypeReference<>() {});
            for (Object item : raw) {
                if (item instanceof Map<?, ?> map) {
                    Object vis = map.get("visibility");
                    if (vis != null && "PUBLIC".equalsIgnoreCase(String.valueOf(vis))) {
                        Map<String, Object> safe = new LinkedHashMap<>();
                        safe.put("url", map.get("url"));
                        safe.put("label", map.get("label") != null ? map.get("label") : map.get("name"));
                        safe.put("visibility", "PUBLIC");
                        out.add(safe);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public Map<String, Object> toCastingCallPublicMap(CastingCallPost p, boolean strictPublic) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("postCode", p.getPostCode());
        m.put("faceRequestId", p.getFaceRequest().getId());
        m.put("title", p.getTitle());
        m.put("projectType", p.getProjectType());
        m.put("synopsis", p.getSynopsis());
        m.put("language", p.getLanguage());
        m.put("shootLocation", p.getShootLocation());
        m.put("auditionLocation", p.getAuditionLocation());
        m.put("auditionStartDate", p.getAuditionStartDate() != null ? p.getAuditionStartDate().toString() : null);
        m.put("auditionEndDate", p.getAuditionEndDate() != null ? p.getAuditionEndDate().toString() : null);
        m.put("status", p.getStatus());
        m.put("publishedAt", p.getPublishedAt() != null ? p.getPublishedAt().toString() : null);
        m.put("closedAt", p.getClosedAt() != null ? p.getClosedAt().toString() : null);
        m.put("castingCompanyId", p.getCastingCompany().getId());
        m.put("castingCompanyName", p.getCastingCompany().getCompanyName());
        m.put("castingCompanyCity", p.getCastingCompany().getCity());
        m.put("castingCompanyType", p.getCastingCompany().getOrganizationType());
        m.put("castingCompanyYear", p.getCastingCompany().getYearEstablished());
        m.put("castingCompanyWebsite", p.getCastingCompany().getWebsite());
        m.put("castingCompanyDescription", p.getCastingCompany().getCompanyDescription());
        m.put("castingCompanyVerified", p.getCastingCompany().isVerifiedBadge());
        m.put("productionHouseId", p.getProductionHouse().getId());
        m.put("productionHouseName", p.getProductionHouse().getCompanyName());
        m.put("productionHouseCity", p.getProductionHouse().getCity());
        m.put("productionHouseType", p.getProductionHouse().getCompanyType());
        m.put("productionHouseYear", p.getProductionHouse().getYearEstablished());
        m.put("productionHouseWebsite", p.getProductionHouse().getWebsiteUrl());
        m.put("productionHouseDescription", p.getProductionHouse().getDescription());
        m.put("productionHouseVerified", p.getProductionHouse().isVerifiedBadge());
        m.put("characters", parseMapListSafe(p.getCharactersPublicJson()));
        m.put("publicMedia", parseMapListSafe(p.getPublicMediaJson()));
        m.put("zeroFeeNotice", "No fee is charged to actors. Report anyone asking for money.");
        if (!strictPublic) {
            m.put("applicationsCount", applicationRepo.findByCastingCallPostIdOrderByAppliedAtDescIdDesc(p.getId()).size());
        }
        return m;
    }

    public Map<String, Object> toInviteMap(AuditionInvite i) {
        ArtistProfile a = i.getArtist();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("faceRequestId", i.getFaceRequest().getId());
        m.put("requestCode", i.getFaceRequest().getRequestCode());
        m.put("projectName", i.getFaceRequest().getProjectName());
        m.put("projectType", i.getFaceRequest().getProjectType());
        m.put("castingCompanyId", i.getCastingCompany().getId());
        m.put("castingCompanyName", i.getCastingCompany().getCompanyName());
        m.put("castingCompanyCity", i.getCastingCompany().getCity());
        m.put("castingCompanyVerified", i.getCastingCompany().isVerifiedBadge());
        m.put("productionHouseId", i.getFaceRequest().getProductionHouse().getId());
        m.put("productionHouseName", i.getFaceRequest().getProductionHouse().getCompanyName());
        m.put("productionHouseCity", i.getFaceRequest().getProductionHouse().getCity());
        m.put("productionHouseVerified", i.getFaceRequest().getProductionHouse().isVerifiedBadge());
        m.put("synopsis", i.getFaceRequest().getSynopsis());
        m.put("language", i.getFaceRequest().getLanguage());
        m.put("shootLocation", i.getFaceRequest().getShootLocation());
        m.put("auditionStartDate", i.getFaceRequest().getAuditionStartDate() != null ? i.getFaceRequest().getAuditionStartDate().toString() : null);
        m.put("auditionEndDate", i.getFaceRequest().getAuditionEndDate() != null ? i.getFaceRequest().getAuditionEndDate().toString() : null);
        m.put("characterId", i.getCharacter().getId());
        m.put("characterName", i.getCharacter().getName());
        m.put("characterDescription", i.getCharacter().getRoleDescription());
        m.put("characterBudget", i.getCharacter().getBudgetPerActor());
        m.put("characterBudgetNote", i.getCharacter().getBudgetNote());
        m.put("artistId", a.getId());
        m.put("artistName", a.getFullName());
        m.put("artistAvatar", a.getAvatarUrl());
        m.put("artistCity", a.getCity());
        m.put("auditionMode", i.getAuditionMode());
        m.put("scheduledDate", i.getScheduledDate() != null ? i.getScheduledDate().toString() : null);
        m.put("scheduledTime", i.getScheduledTime());
        m.put("locationOrInstructions", i.getLocationOrInstructions());
        m.put("inviteMessage", i.getInviteMessage());
        m.put("characterBriefSnapshot", i.getCharacterBriefSnapshot());
        m.put("status", i.getStatus());
        m.put("declineReason", i.getDeclineReason());
        Audition linkedAu = i.getAuditionId() != null ? auditionRepo.findById(i.getAuditionId()).orElse(null) : null;
        ShortlistedProfile sp = shortlistRepo.findFirstByCharacterIdAndArtistId(i.getCharacter().getId(), a.getId()).orElse(null);
        String applicationStatus = "";
        if (sp != null) {
            String phDec = upper(sp.getPhDecision());
            String bkSt = upper(sp.getBookingStatus());
            if ("CONFIRMED".equals(bkSt) || "OFFER_ACCEPTED".equals(bkSt) || "ADVANCE_PAID".equals(bkSt) || "SELECTED".equals(phDec)) {
                applicationStatus = "SELECTED";
            } else if ("REJECTED".equals(phDec)) {
                applicationStatus = "REJECTED";
            } else {
                applicationStatus = "SHORTLISTED";
            }
        } else if (linkedAu != null && "COMPLETED".equalsIgnoreCase(linkedAu.getStatus())) {
            applicationStatus = "AUDITION_COMPLETED";
        }
        String effectiveTapeUrl = notBlank(i.getSelfTapeVideoUrl())
                ? i.getSelfTapeVideoUrl()
                : (linkedAu != null && notBlank(linkedAu.getSelfTapeVideoUrl()) ? linkedAu.getSelfTapeVideoUrl() : null);
        LocalDateTime updatedAt = i.getUpdatedAt();
        if (linkedAu != null && linkedAu.getUpdatedAt() != null && (updatedAt == null || linkedAu.getUpdatedAt().isAfter(updatedAt))) {
            updatedAt = linkedAu.getUpdatedAt();
        }
        if (i.getRespondedAt() != null && (updatedAt == null || i.getRespondedAt().isAfter(updatedAt))) {
            updatedAt = i.getRespondedAt();
        }
        m.put("selfTapeVideoUrl", effectiveTapeUrl);
        m.put("auditionId", i.getAuditionId());
        m.put("auditionStatus", linkedAu != null ? linkedAu.getStatus() : null);
        m.put("rating", linkedAu != null ? linkedAu.getRating() : null);
        m.put("feedback", linkedAu != null ? linkedAu.getNotes() : null);
        m.put("applicationStatus", applicationStatus);
        m.put("respondedAt", i.getRespondedAt() != null ? i.getRespondedAt().toString() : null);
        m.put("createdAt", i.getCreatedAt() != null ? i.getCreatedAt().toString() : null);
        m.put("updatedAt", updatedAt != null ? updatedAt.toString() : null);
        return m;
    }

    public Map<String, Object> toApplicationMap(CastingCallApplication ap, boolean includeProjectHeader) {
        ArtistProfile a = ap.getArtist();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", ap.getId());
        m.put("castingCallPostId", ap.getCastingCallPost().getId());
        m.put("faceRequestId", ap.getFaceRequest().getId());
        if (includeProjectHeader) {
            m.put("projectName", ap.getFaceRequest().getProjectName());
            m.put("projectType", ap.getFaceRequest().getProjectType());
            m.put("castingCompanyName", ap.getFaceRequest().getCastingCompany().getCompanyName());
        }
        m.put("characterId", ap.getCharacter() != null ? ap.getCharacter().getId() : null);
        m.put("characterName", ap.getCharacter() != null ? ap.getCharacter().getName() : "Open Role");
        m.put("artistId", a.getId());
        m.put("artistName", a.getFullName());
        m.put("artistGender", a.getGender());
        m.put("artistAge", a.getAge());
        m.put("artistCity", a.getCity());
        m.put("artistLanguages", a.getLanguages());
        m.put("artistSkills", a.getSkills());
        m.put("photoUrl", notBlank(ap.getPhotoUrlSnapshot()) ? ap.getPhotoUrlSnapshot() : a.getAvatarUrl());
        m.put("showreelUrl", notBlank(ap.getShowreelUrlSnapshot()) ? ap.getShowreelUrlSnapshot() : a.getVideoUrl());
        m.put("coverMessage", ap.getCoverMessage());
        m.put("status", ap.getStatus());
        m.put("castingNotes", ap.getCastingNotes());
        m.put("linkedAuditionId", ap.getLinkedAuditionId());
        m.put("appliedAt", ap.getAppliedAt() != null ? ap.getAppliedAt().toString() : null);
        m.put("reviewedAt", ap.getReviewedAt() != null ? ap.getReviewedAt().toString() : null);
        return m;
    }

    public Map<String, Object> toConfirmationMap(ProductionConfirmation c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("faceRequestId", c.getFaceRequest().getId());
        m.put("shortlistedProfileId", c.getShortlistedProfile().getId());
        m.put("characterId", c.getCharacter().getId());
        m.put("characterName", c.getCharacter().getName());
        m.put("artistId", c.getArtist().getId());
        m.put("actorName", c.getArtist().getFullName());
        m.put("actorAvatar", c.getArtist().getAvatarUrl());
        m.put("actorCity", c.getArtist().getCity());
        m.put("confirmedAdvanceAmount", c.getConfirmedAdvanceAmount());
        m.put("characterBudget", c.getCharacter().getBudgetPerActor());
        m.put("notes", c.getNotes());
        m.put("status", c.getStatus());
        m.put("sentToCastingAt", c.getSentToCastingAt() != null ? c.getSentToCastingAt().toString() : null);
        return m;
    }

    public Map<String, Object> toBookingOfferMap(BookingOffer o) {
        ActorPayment ap = actorPaymentRepo.findByShortlistedProfileId(o.getShortlistedProfile().getId()).orElse(null);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("faceRequestId", o.getFaceRequest().getId());
        m.put("requestCode", o.getFaceRequest().getRequestCode());
        m.put("projectName", o.getFaceRequest().getProjectName());
        m.put("shortlistedProfileId", o.getShortlistedProfile().getId());
        m.put("confirmationId", o.getConfirmation().getId());
        m.put("characterId", o.getCharacter().getId());
        m.put("characterName", o.getCharacter().getName());
        m.put("castingCompanyName", o.getCastingCompany().getCompanyName());
        m.put("artistId", o.getArtist().getId());
        m.put("actorName", o.getArtist().getFullName());
        m.put("roleName", o.getRoleName());
        m.put("shootStartDate", o.getShootStartDate() != null ? o.getShootStartDate().toString() : null);
        m.put("shootEndDate", o.getShootEndDate() != null ? o.getShootEndDate().toString() : null);
        m.put("totalFeeAmount", o.getTotalFeeAmount());
        m.put("advanceAmount", o.getAdvanceAmount());
        m.put("termsNote", o.getTermsNote());
        m.put("status", o.getStatus());
        m.put("actorResponseNote", o.getActorResponseNote());
        m.put("sentAt", o.getSentAt() != null ? o.getSentAt().toString() : null);
        m.put("respondedAt", o.getRespondedAt() != null ? o.getRespondedAt().toString() : null);
        m.put("confirmedAt", o.getConfirmedAt() != null ? o.getConfirmedAt().toString() : null);
        if (ap != null) {
            m.put("actorPaymentId", ap.getId());
            m.put("actorPaymentStatus", ap.getStatus());
            m.put("advancePaidAmount", ap.getPaidAmount());
            m.put("tdsAmount", ap.getTdsAmount());
            m.put("netPayableAmount", ap.getNetPayableAmount());
            m.put("referenceId", ap.getReferenceId());
        }
        return m;
    }

    private Map<String, Object> toActorAuditionMap(Audition au) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", au.getId());
        m.put("faceRequestId", au.getFaceRequest().getId());
        m.put("projectName", au.getFaceRequest().getProjectName());
        m.put("castingCompanyName", au.getFaceRequest().getCastingCompany().getCompanyName());
        m.put("characterName", au.getCharacter().getName());
        m.put("auditionMode", au.getAuditionMode());
        m.put("scheduledDate", au.getScheduledDate() != null ? au.getScheduledDate().toString() : null);
        m.put("scheduledTime", au.getScheduledTime());
        m.put("locationOrInstructions", au.getLocationOrInstructions());
        m.put("selfTapeVideoUrl", au.getSelfTapeVideoUrl());
        m.put("status", au.getStatus());
        m.put("rating", au.getRating());
        m.put("notes", au.getNotes());
        return m;
    }

    private List<Long> findArtistIds(UserAccount actorUser) {
        if (actorUser == null || actorUser.getEmail() == null) return List.of();
        return artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(actorUser.getEmail().trim())
                .stream().map(ArtistProfile::getId).toList();
    }

    private List<Map<String, Object>> parseMapListSafe(String json) {
        if (json == null || json.isBlank()) return List.of();
        try { return JSON.readValue(json, LIST_MAP_TYPE); } catch (Exception e) { return List.of(); }
    }

    private String toJsonSafe(Object o) {
        try { return JSON.writeValueAsString(o); } catch (Exception e) { return "[]"; }
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static String trimOrNull(String v) { return v == null || v.isBlank() ? null : v.trim(); }
    private static boolean notBlank(String v) { return v != null && !v.isBlank(); }
    private static String nonBlank(String a, String b) { return notBlank(a) ? a : (b != null ? b : ""); }
    private static String safeLower(String v) { return v == null ? "" : v.trim().toLowerCase(Locale.ROOT); }
    private static String upper(String v) { return v == null ? "" : v.trim().toUpperCase(Locale.ROOT); }
    private static Long parseLongOrNull(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return Long.parseLong(String.valueOf(o).trim()); } catch (NumberFormatException e) { return null; }
    }
    private static BigDecimal parseDecimalOrNull(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return new BigDecimal(String.valueOf(o).trim()); } catch (NumberFormatException e) { return null; }
    }
    private static LocalDate parseDateOrNull(String v) {
        if (v == null || v.isBlank()) return null;
        try { return LocalDate.parse(v.trim()); } catch (Exception e) { return null; }
    }
}
