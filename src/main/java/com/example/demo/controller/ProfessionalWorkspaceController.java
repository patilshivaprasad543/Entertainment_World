package com.example.demo.controller;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.AccountPreferenceAlertService;
import com.example.demo.service.PortalBridgeService;
import com.example.demo.service.RoleAuthService;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.enums.HireRequestStatus;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.Campaign;
import com.talentplatform.brand.model.HireRequest;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.CampaignRepository;
import com.talentplatform.brand.repository.HireRequestRepository;
import com.talentplatform.brand.repository.TalentProfileRepository;
import in.sp.main.entity.ActorOffer;
import in.sp.main.entity.ArtistContract;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.AuditionSchedule;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.entity.CommunicationMessage;
import in.sp.main.entity.ProductionExpense;
import in.sp.main.entity.ProductionScheduleItem;
import in.sp.main.entity.ProjectApplication;
import in.sp.main.repository.ActorOfferRepository;
import in.sp.main.repository.ArtistContractRepository;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.AuditionScheduleRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.repository.CommunicationMessageRepository;
import in.sp.main.repository.ProductionExpenseRepository;
import in.sp.main.repository.ProductionScheduleItemRepository;
import in.sp.main.repository.ProjectApplicationRepository;
import in.sp.main.service.FileStorageService;
import in.sp.main.service.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/professional")
public class ProfessionalWorkspaceController {

    private static final Path VIDEO_DIR = Paths.get("uploads", "profile-videos").toAbsolutePath().normalize();

    private final SessionAuthService sessionAuthService;
    private final UserAccountRepository userAccountRepository;
    private final PortalBridgeService portalBridgeService;
    private final ProfessionalVideoRepository videoRepository;
    private final ProfessionalAvailabilityRepository availabilityRepository;
    private final EventProfessionalBookingRepository eventBookingRepository;
    private final VendorNotificationRepository vendorNotificationRepository;
    private final ArtistProfileRepository artistRepo;
    private final ProjectApplicationRepository applicationRepo;
    private final AuditionScheduleRepository auditionRepo;
    private final CastingProjectRepository castingProjectRepo;
    private final CastingCompanyRepository castingCompanyRepo;
    private final ActorOfferRepository actorOfferRepo;
    private final ArtistContractRepository artistContractRepo;
    private final CommunicationMessageRepository communicationMessageRepo;
    private final ProductionExpenseRepository productionExpenseRepo;
    private final ProductionScheduleItemRepository shootScheduleRepo;
    private final FileStorageService fileStorage;
    private final TalentProfileRepository talentRepo;
    private final HireRequestRepository hireRequestRepo;
    private final BrandProfileRepository brandProfileRepo;
    private final CampaignRepository campaignRepo;
    private final NotificationService notificationService;
    private final PlatformPaymentRecordRepository platformPaymentRecordRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private EventPaymentRecordRepository eventPaymentRecordRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.SubscriptionService subscriptionService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.ProfessionalPlanGuardService planGuardService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.ProfessionalAvailabilitySyncService availabilitySyncService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.RazorpayPaymentTransactionRepository razorpayTxRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.service.BrandProfessionalContractService brandContractService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.CastingCharacterRepository frCharRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.EventScheduleItemRepository eventScheduleRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.repository.BrandProfessionalContractRepository brandContractRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.repository.DirectContractRepository directContractRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.CampaignParticipantRepository campaignParticipantRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.repository.BrandCampaignPitchRepository brandCampaignPitchRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.UserDashboardFlowService userDashboardFlowService;

    public ProfessionalWorkspaceController(
            SessionAuthService sessionAuthService,
            UserAccountRepository userAccountRepository,
            PortalBridgeService portalBridgeService,
            ProfessionalVideoRepository videoRepository,
            ProfessionalAvailabilityRepository availabilityRepository,
            EventProfessionalBookingRepository eventBookingRepository,
            VendorNotificationRepository vendorNotificationRepository,
            ArtistProfileRepository artistRepo,
            ProjectApplicationRepository applicationRepo,
            AuditionScheduleRepository auditionRepo,
            CastingProjectRepository castingProjectRepo,
            CastingCompanyRepository castingCompanyRepo,
            ActorOfferRepository actorOfferRepo,
            ArtistContractRepository artistContractRepo,
            CommunicationMessageRepository communicationMessageRepo,
            ProductionExpenseRepository productionExpenseRepo,
            ProductionScheduleItemRepository shootScheduleRepo,
            FileStorageService fileStorage,
            TalentProfileRepository talentRepo,
            HireRequestRepository hireRequestRepo,
            BrandProfileRepository brandProfileRepo,
            CampaignRepository campaignRepo,
            NotificationService notificationService,
            PlatformPaymentRecordRepository platformPaymentRecordRepo
    ) {
        this.sessionAuthService = sessionAuthService;
        this.userAccountRepository = userAccountRepository;
        this.portalBridgeService = portalBridgeService;
        this.videoRepository = videoRepository;
        this.availabilityRepository = availabilityRepository;
        this.eventBookingRepository = eventBookingRepository;
        this.vendorNotificationRepository = vendorNotificationRepository;
        this.artistRepo = artistRepo;
        this.applicationRepo = applicationRepo;
        this.auditionRepo = auditionRepo;
        this.castingProjectRepo = castingProjectRepo;
        this.castingCompanyRepo = castingCompanyRepo;
        this.actorOfferRepo = actorOfferRepo;
        this.artistContractRepo = artistContractRepo;
        this.communicationMessageRepo = communicationMessageRepo;
        this.productionExpenseRepo = productionExpenseRepo;
        this.shootScheduleRepo = shootScheduleRepo;
        this.fileStorage = fileStorage;
        this.talentRepo = talentRepo;
        this.hireRequestRepo = hireRequestRepo;
        this.brandProfileRepo = brandProfileRepo;
        this.campaignRepo = campaignRepo;
        this.notificationService = notificationService;
        this.platformPaymentRecordRepo = platformPaymentRecordRepo;
    }

    @GetMapping("/overview")
    public Map<String, Object> overview(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        List<Long> artistIds = findAllArtistIdsForUser(me);

        List<ProjectApplication> myApps = artistIds.stream()
                .flatMap(aid -> applicationRepo.findByArtistIdOrderByAppliedAtDesc(aid).stream())
                .toList();
        long applicationsCount = myApps.size();
        long shortlistedCount = myApps.stream()
                .filter(app -> "SHORTLISTED".equalsIgnoreCase(app.getStatus()) || "SELECTED".equalsIgnoreCase(app.getStatus()) || "ACCEPTED".equalsIgnoreCase(app.getStatus()))
                .count();
        long auditionsCount = artistIds.stream()
                .mapToLong(aid -> auditionRepo.findByArtistIdOrderByAuditionDateAscIdDesc(aid).size())
                .sum();

        List<EventProfessionalBooking> eventBookings = eventBookingRepository.findByProfessionalOrderByIdDesc(me);
        BigDecimal eventEarnings = eventBookings.stream()
                .filter(b -> "CONFIRMED".equalsIgnoreCase(b.getStatus()) || "COMPLETED".equalsIgnoreCase(b.getStatus()))
                .map(b -> b.getCounterOfferFee() != null ? b.getCounterOfferFee() : b.getOfferedFee())
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<ProductionExpense> castingExpenses = artistIds.isEmpty()
                ? List.of()
                : productionExpenseRepo.findByArtistIdInOrderByExpenseDateDescIdDesc(artistIds);
        BigDecimal castingPaidInr = castingExpenses.stream()
                .filter(e -> "PAID".equalsIgnoreCase(e.getPaymentStatus()) || "REIMBURSED".equalsIgnoreCase(e.getPaymentStatus()))
                .map(ProductionExpense::getAmountInr)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal castingPendingInr = castingExpenses.stream()
                .filter(e -> "PENDING".equalsIgnoreCase(e.getPaymentStatus()))
                .map(ProductionExpense::getAmountInr)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal confirmedEarnings = eventEarnings.add(castingPaidInr);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("profile", portalBridgeService.toSessionUserMap(me));
        res.put("applicationsCount", applicationsCount);
        res.put("shortlistedCount", shortlistedCount);
        res.put("auditionsCount", auditionsCount);
        res.put("earningsInr", confirmedEarnings);
        res.put("castingPaidInr", castingPaidInr);
        res.put("castingPendingInr", castingPendingInr);
        res.put("videosCount", videoRepository.countByUser(me));
        if (planGuardService != null) {
            res.put("planUsage", planGuardService.getPlanStatus(me));
        }
        return res;
    }

    @GetMapping("/plan-status")
    public Map<String, Object> planStatus(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        if (planGuardService == null) {
            return Map.of("tier", "FREE", "planName", "Professional Free");
        }
        return planGuardService.getPlanStatus(me);
    }

    @GetMapping("/profile")
    public Map<String, Object> getProfile(HttpServletRequest request) {
        return portalBridgeService.toSessionUserMap(requireProfessional(request));
    }

    private static String rejectIfLockedChanged(String existing, String incoming, String fieldLabel) {
        String ex = existing == null ? "" : existing.trim();
        String in = incoming == null ? "" : incoming.trim();
        if (!ex.isEmpty() && !in.isEmpty() && !ex.equalsIgnoreCase(in)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, fieldLabel + " cannot be changed once saved.");
        }
        return ex.isEmpty() ? (in.isEmpty() ? null : in) : ex;
    }

    @PutMapping("/profile")
    public Map<String, Object> updateProfile(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        if (body.containsKey("fullName")) {
            String nextName = rejectIfLockedChanged(me.getFullName(), str(body.get("fullName")), "Full Name");
            if (nextName != null) me.setFullName(nextName);
        }
        if (body.containsKey("professionalCategory")) {
            String nextCat = rejectIfLockedChanged(me.getProfessionalCategory(), str(body.get("professionalCategory")), "Primary Category");
            if (nextCat != null) me.setProfessionalCategory(nextCat);
        }
        if (body.containsKey("dateOfBirth")) {
            me.setDateOfBirth(rejectIfLockedChanged(me.getDateOfBirth(), str(body.get("dateOfBirth")), "Date of Birth"));
        }
        String computedExp = computeExperienceFromDob(me.getDateOfBirth(), me.getActingStartAge());
        if (computedExp != null) {
            me.setExperienceCategory(computedExp);
        } else if (body.containsKey("experienceCategory")) {
            me.setExperienceCategory(strOrNull(body.get("experienceCategory")));
        }
        if (body.containsKey("gender")) {
            me.setGender(rejectIfLockedChanged(me.getGender(), str(body.get("gender")), "Gender"));
        }
        if (body.containsKey("phone")) me.setPhone(strOrNull(body.get("phone")));
        if (body.containsKey("city")) me.setCity(strOrNull(body.get("city")));
        if (body.containsKey("shippingAddress")) me.setShippingAddress(strOrNull(body.get("shippingAddress")));
        if (body.containsKey("shippingPinCode")) me.setShippingPinCode(strOrNull(body.get("shippingPinCode")));
        if (body.containsKey("portfolioOrBio")) me.setPortfolioOrBio(strOrNull(body.get("portfolioOrBio")));
        List<ProfessionalAvailability> calDates = availabilityRepository.findByUserOrderByAvailableDateAsc(me);
        if (!calDates.isEmpty()) {
            me.setAvailabilityLabel(computeAvailabilityLabelFromCalendar(calDates));
        } else if (body.containsKey("availabilityLabel")) {
            me.setAvailabilityLabel(str(body.get("availabilityLabel")));
        }

        UserAccount saved = userAccountRepository.save(me);
        portalBridgeService.syncProfessionalProfiles(saved);
        Long followerCount = null;
        if (body.containsKey("followerCount") && body.get("followerCount") != null) {
            try {
                followerCount = Long.parseLong(String.valueOf(body.get("followerCount")).trim());
            } catch (NumberFormatException ignored) {}
        }
        String influencerPlatform = strOrNull(body.get("influencerPlatform"));
        if (followerCount != null || influencerPlatform != null) {
            portalBridgeService.syncInfluencerStats(saved, followerCount, influencerPlatform);
        }
        return portalBridgeService.toSessionUserMap(saved);
    }

    @PostMapping(value = "/profile/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadPhoto(@RequestParam("file") MultipartFile file, HttpServletRequest request) throws IOException {
        UserAccount me = requireProfessional(request);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select an image file.");
        }
        Files.createDirectories(RoleAuthService.PHOTO_DIR);
        String safeName = UUID.randomUUID() + "_" + sanitizeFilename(file.getOriginalFilename(), "photo.jpg");
        Files.copy(file.getInputStream(), RoleAuthService.PHOTO_DIR.resolve(safeName), StandardCopyOption.REPLACE_EXISTING);
        me.setProfilePhotoFileName(safeName);
        UserAccount saved = userAccountRepository.save(me);
        portalBridgeService.syncProfessionalProfiles(saved);
        return Map.of("profilePhotoUrl", PortalBridgeService.buildPhotoUrl(safeName), "profile", portalBridgeService.toSessionUserMap(saved));
    }

    @GetMapping("/videos")
    public List<Map<String, Object>> listVideos(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        return videoRepository.findByUserOrderByUploadedAtDescIdDesc(me).stream()
                .filter(v -> !"COMPANY_PROMO".equalsIgnoreCase(v.getVideoType()))
                .map(this::toVideoMap)
                .toList();
    }

    @PostMapping(value = "/videos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadVideo(
            @RequestParam("title") String title,
            @RequestParam(value = "category", defaultValue = "Showreel") String category,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request
    ) throws IOException {
        UserAccount me = requireProfessional(request);
        if (title == null || title.isBlank() || file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Video title and file are required.");
        }
        if (planGuardService != null) {
            planGuardService.requireVideoUploadSlot(me);
        }
        Files.createDirectories(VIDEO_DIR);
        String safeName = UUID.randomUUID() + "_" + sanitizeFilename(file.getOriginalFilename(), "reel.mp4");
        Files.copy(file.getInputStream(), VIDEO_DIR.resolve(safeName), StandardCopyOption.REPLACE_EXISTING);

        ProfessionalVideo video = new ProfessionalVideo();
        video.setUser(me);
        video.setTitle(title.trim());
        video.setCategory(category.trim());
        video.setFileName(safeName);
        video.setVideoUrl("/api/professional/videos/file/" + safeName);
        video.setMimeType(file.getContentType());
        video.setSizeBytes(file.getSize());
        video.setDurationLabel(Math.max(1, Math.round(file.getSize() / (1024.0 * 1024.0))) + " MB");
        ProfessionalVideo saved = videoRepository.save(video);

        artistRepo.findByEmailIgnoreCase(me.getEmail()).ifPresent(a -> {
            a.setHasVideo(true);
            a.setVideoTitle(saved.getTitle());
            a.setVideoUrl(saved.getVideoUrl());
            artistRepo.save(a);
        });
        if (userDashboardFlowService != null) {
            userDashboardFlowService.notifyFollowedProfessionalNewVideo(me, saved);
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(toVideoMap(saved));
    }

    @GetMapping("/videos/file/{fileName}")
    public ResponseEntity<Resource> serveVideo(@PathVariable("fileName") String fileName) throws IOException {
        Path path = VIDEO_DIR.resolve(fileName).normalize();
        if (!path.startsWith(VIDEO_DIR) || !Files.exists(path)) {
            return ResponseEntity.notFound().build();
        }
        Resource resource = new UrlResource(path.toUri());
        String contentType = Files.probeContentType(path);
        return ResponseEntity.ok()
                .contentType(contentType != null ? MediaType.parseMediaType(contentType) : MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + fileName + "\"")
                .body(resource);
    }

    @DeleteMapping("/videos/{id}")
    public Map<String, Boolean> deleteVideo(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        ProfessionalVideo video = videoRepository.findByIdAndUser(id, me)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Video not found."));
        videoRepository.delete(video);
        return Map.of("deleted", true);
    }

    private int resolveCompanyPromoLimit(UserAccount me) {
        if (planGuardService != null) {
            return planGuardService.resolveLimits(me).promotionsLimit();
        }
        String tier = "FREE";
        if (subscriptionService != null) {
            UserSubscription active = subscriptionService.ensureActiveOrDefaultFree(me);
            if (active != null && active.getPlan() != null && active.getPlan().getTier() != null) {
                tier = active.getPlan().getTier().trim().toUpperCase(Locale.ROOT);
            }
        }
        return switch (tier) {
            case "PRO" -> -1;
            case "PREMIUM" -> 10;
            default -> 2;
        };
    }

    private String resolvePlanLabel(UserAccount me) {
        if (subscriptionService != null) {
            UserSubscription active = subscriptionService.ensureActiveOrDefaultFree(me);
            if (active != null && active.getPlan() != null) {
                return active.getPlan().getPlanName();
            }
        }
        return "Professional Basic";
    }

    @GetMapping("/company-promos")
    public Map<String, Object> listCompanyPromos(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        List<Map<String, Object>> items = videoRepository.findByUserAndVideoTypeOrderByUploadedAtDescIdDesc(me, "COMPANY_PROMO")
                .stream()
                .map(this::toVideoMap)
                .toList();
        int limit = resolveCompanyPromoLimit(me);
        long used = planGuardService != null ? planGuardService.countMonthlyPromotions(me) : items.size();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("planName", resolvePlanLabel(me));
        out.put("limit", limit);
        out.put("used", used);
        out.put("items", items);
        return out;
    }

    @PostMapping(value = "/company-promos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadCompanyPromo(
            @RequestParam("title") String title,
            @RequestParam("companyName") String companyName,
            @RequestParam(value = "category", defaultValue = "Brand Commercial") String category,
            @RequestParam(value = "description", required = false, defaultValue = "") String description,
            @RequestParam(value = "videoUrl", required = false, defaultValue = "") String externalVideoUrl,
            @RequestParam(value = "file", required = false) MultipartFile file,
            HttpServletRequest request
    ) throws IOException {
        UserAccount me = requireProfessional(request);
        if (title == null || title.isBlank() || companyName == null || companyName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Promo title and company name are required.");
        }
        if (planGuardService != null) {
            planGuardService.requirePromotionSlot(me);
        } else {
            int limit = resolveCompanyPromoLimit(me);
            long used = videoRepository.countByUserAndVideoType(me, "COMPANY_PROMO");
            if (limit >= 0 && used >= limit) {
                throw new ResponseStatusException(
                        HttpStatus.PAYMENT_REQUIRED,
                        "Plan limit reached: Your " + resolvePlanLabel(me) + " plan allows up to " + limit
                                + " promotions. Upgrade your plan in Plans & Billing to upload more."
                );
            }
        }

        boolean hasFile = file != null && !file.isEmpty();
        String trimmedUrl = externalVideoUrl == null ? "" : externalVideoUrl.trim();
        if (!hasFile && trimmedUrl.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please upload a video file or provide a video URL.");
        }
        if (!hasFile && !trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Video URL must start with http:// or https://");
        }

        ProfessionalVideo video = new ProfessionalVideo();
        video.setUser(me);
        video.setVideoType("COMPANY_PROMO");
        video.setTitle(title.trim());
        video.setCompanyName(companyName.trim());
        video.setCategory(category == null || category.isBlank() ? "Brand Commercial" : category.trim());
        video.setDescription(description == null ? "" : description.trim());

        if (hasFile) {
            Files.createDirectories(VIDEO_DIR);
            String safeName = UUID.randomUUID() + "_" + sanitizeFilename(file.getOriginalFilename(), "company-promo.mp4");
            Files.copy(file.getInputStream(), VIDEO_DIR.resolve(safeName), StandardCopyOption.REPLACE_EXISTING);
            video.setFileName(safeName);
            video.setVideoUrl("/api/professional/videos/file/" + safeName);
            video.setMimeType(file.getContentType());
            video.setSizeBytes(file.getSize());
            video.setDurationLabel(Math.max(1, Math.round(file.getSize() / (1024.0 * 1024.0))) + " MB");
        } else {
            video.setVideoUrl(trimmedUrl);
            video.setDurationLabel("External Link");
        }

        ProfessionalVideo saved = videoRepository.save(video);
        if (userDashboardFlowService != null) {
            userDashboardFlowService.notifyFollowedProfessionalNewVideo(me, saved);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(toVideoMap(saved));
    }

    @DeleteMapping("/company-promos/{id}")
    public Map<String, Boolean> deleteCompanyPromo(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        ProfessionalVideo video = videoRepository.findByIdAndUser(id, me)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Company promotional video not found."));
        if (!"COMPANY_PROMO".equalsIgnoreCase(video.getVideoType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not a company promotional video.");
        }
        videoRepository.delete(video);
        return Map.of("deleted", true);
    }

    @GetMapping("/availability")
    public List<Map<String, Object>> listAvailability(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        if (availabilitySyncService != null) {
            return availabilitySyncService.syncAndListForUser(me);
        }
        return availabilityRepository.findByUserOrderByAvailableDateAsc(me).stream()
                .map(a -> Map.<String, Object>of(
                        "id", a.getId(),
                        "date", a.getAvailableDate().toString(),
                        "status", a.getStatus(),
                        "note", a.getNote() == null ? "" : a.getNote()
                ))
                .toList();
    }

    @GetMapping("/availability/check")
    public Map<String, Object> checkAvailability(
            @RequestParam("date") String date,
            @RequestParam(value = "purpose", required = false) String purpose,
            HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        LocalDate targetDate = LocalDate.parse(date.trim());
        if (availabilitySyncService != null) {
            return availabilitySyncService.checkAvailabilityForPurpose(me, targetDate, purpose);
        }
        return Map.of("date", targetDate.toString(), "available", true, "promotionAvailable", true, "status", "AVAILABLE");
    }

    @PutMapping("/availability")
    public Map<String, Object> saveAvailability(@RequestBody Map<String, String> body, HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        String dateStr = body.getOrDefault("date", "").trim();
        if (dateStr.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date is required.");
        LocalDate date = LocalDate.parse(dateStr);
        String status = body.getOrDefault("status", "AVAILABLE").toUpperCase(Locale.ROOT);
        String note = body.getOrDefault("note", "").trim();
        if (availabilitySyncService != null) {
            return availabilitySyncService.markManualAvailability(me, date, status, note);
        }
        ProfessionalAvailability item = availabilityRepository.findByUserAndAvailableDate(me, date)
                .orElseGet(ProfessionalAvailability::new);
        item.setUser(me);
        item.setAvailableDate(date);
        item.setStatus(status);
        item.setNote(note);
        ProfessionalAvailability saved = availabilityRepository.save(item);
        syncAvailabilityLabelFromCalendar(me);
        return Map.of("id", saved.getId(), "date", saved.getAvailableDate().toString(), "status", saved.getStatus(), "note", saved.getNote());
    }

    @DeleteMapping("/availability/{date}")
    public Map<String, Boolean> deleteAvailability(@PathVariable("date") String date, HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        if (availabilitySyncService != null) {
            availabilitySyncService.deleteOrClearAvailability(me, LocalDate.parse(date));
            return Map.of("deleted", true);
        }
        availabilityRepository.findByUserAndAvailableDate(me, LocalDate.parse(date))
                .ifPresent(availabilityRepository::delete);
        syncAvailabilityLabelFromCalendar(me);
        return Map.of("deleted", true);
    }

    @PostMapping("/schedule/modify-date")
    @org.springframework.transaction.annotation.Transactional
    public Map<String, Object> modifyScheduleDate(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        LocalDate today = LocalDate.now();

        String sourceKeyRaw = str(body.get("sourceKey"));
        String sourceType = str(body.get("sourceType")).toUpperCase(Locale.ROOT);
        Long sourceId = null;
        if (body.get("sourceId") != null && !str(body.get("sourceId")).isBlank()) {
            try { sourceId = Long.valueOf(str(body.get("sourceId"))); }
            catch (NumberFormatException ignored) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid schedule item id."); }
        }
        if ((sourceType.isBlank() || sourceId == null) && !sourceKeyRaw.isBlank()) {
            String pref = str(body.get("category")).toUpperCase(Locale.ROOT);
            String chosen = pickSourceKeyToken(sourceKeyRaw, pref);
            if (chosen != null && chosen.contains(":")) {
                String[] parts = chosen.split(":", 2);
                if (sourceType.isBlank()) sourceType = parts[0].trim().toUpperCase(Locale.ROOT);
                if (sourceId == null) {
                    try { sourceId = Long.valueOf(parts[1].trim()); }
                    catch (NumberFormatException ignored) { sourceId = null; }
                }
            }
        }
        if (sourceType.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Schedule item type is required.");
        }

        String action = str(body.get("action")).toUpperCase(Locale.ROOT);
        boolean isCancel = "CANCEL".equals(action) || "REMOVE".equals(action);
        String oldDateStr = str(body.get("oldDate"));
        String newDateStr = str(body.get("newDate"));
        LocalDate oldDate = null;
        try {
            if (!oldDateStr.isBlank()) oldDate = LocalDate.parse(oldDateStr);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dates must be in YYYY-MM-DD format.");
        }
        if (oldDate != null && oldDate.isBefore(today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only upcoming and current schedule dates can be modified. Past dates are locked.");
        }

        String startTime = str(body.get("startTime"));
        String endTime = str(body.get("endTime"));
        String reason = str(body.get("reason"));
        String fallbackLabel = str(body.get("title"));

        if (isCancel) {
            return cancelSingleScheduleItem(me, today, sourceType, sourceId, oldDate, reason, fallbackLabel);
        }

        if (newDateStr.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a new date.");
        }
        LocalDate newDate;
        try {
            newDate = LocalDate.parse(newDateStr);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dates must be in YYYY-MM-DD format.");
        }
        if (newDate.isBefore(today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New date must be today or a future date.");
        }

        if (oldDate != null && newDate.equals(oldDate) && startTime.isBlank() && endTime.isBlank() && reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose a different date or update the time/note.");
        }

        String message;
        String effectiveOldDate = oldDate != null ? oldDate.toString() : "";
        boolean updated = true;

        switch (sourceType) {
            case "SHOOT" -> {
                if (sourceId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Shoot schedule id is required.");
                Set<Long> myArtistIds = new HashSet<>(findAllArtistIdsForUser(me));
                ProductionScheduleItem item = shootScheduleRepo.findById(sourceId)
                        .filter(s -> s.getAssignedArtists() != null && s.getAssignedArtists().stream().anyMatch(a -> myArtistIds.contains(a.getId())))
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shoot schedule not found for your account."));
                LocalDate current = item.getScheduleDate();
                if (current == null || current.isBefore(today)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Past shoot schedules cannot be modified.");
                }
                effectiveOldDate = current.toString();
                item.setScheduleDate(newDate);
                if (!startTime.isBlank()) item.setCallTime(startTime);
                if (!endTime.isBlank()) item.setWrapTime(endTime);
                if (!reason.isBlank()) {
                    String noteLine = "[Date changed " + current + " → " + newDate + " by " + me.getFullName() + ": " + reason + "]";
                    item.setSceneNotes(item.getSceneNotes() == null || item.getSceneNotes().isBlank()
                            ? noteLine : item.getSceneNotes().trim() + "\n" + noteLine);
                }
                shootScheduleRepo.save(item);
                if (availabilitySyncService != null) availabilitySyncService.syncForUser(me);
                if (item.getCompanyId() != null) {
                    final String prevDt = effectiveOldDate;
                    castingCompanyRepo.findById(item.getCompanyId()).ifPresent(company -> {
                        try {
                            String projTitle = item.getProject() != null && item.getProject().getProjectTitle() != null
                                    ? item.getProject().getProjectTitle() : "Production Shoot";
                            notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                                    "Shoot Date Modified: " + me.getFullName(),
                                    me.getFullName() + " updated shoot date for \"" + projTitle + "\" from "
                                            + prevDt + " to " + newDate
                                            + (reason.isBlank() ? "." : " (Reason: " + reason + ")."));
                        } catch (Exception ignored) {}
                    });
                }
                message = "Shoot schedule date updated to " + newDate + ".";
            }
            case "AUDITION" -> {
                if (sourceId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Audition id is required.");
                List<Long> artistIds = findAllArtistIdsForUser(me);
                AuditionSchedule schedule = auditionRepo.findById(sourceId)
                        .filter(s -> artistIds.contains(s.getArtistId()))
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audition schedule not found for your account."));
                LocalDate current = schedule.getAuditionDate();
                if (current == null || current.isBefore(today)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Past auditions cannot be modified.");
                }
                effectiveOldDate = current.toString();
                schedule.setRescheduleRequestedDate(newDate);
                schedule.setAuditionDate(newDate);
                if (!startTime.isBlank()) {
                    schedule.setAuditionTime(startTime);
                    schedule.setRescheduleRequestedTime(startTime);
                }
                if (!reason.isBlank()) {
                    schedule.setRescheduleReason(reason);
                }
                schedule.setStatus("RESCHEDULED");
                schedule.setUpdatedAt(LocalDateTime.now());
                AuditionSchedule saved = auditionRepo.save(schedule);
                if (saved.getCompanyId() != null) {
                    final String prevDt = effectiveOldDate;
                    castingCompanyRepo.findById(saved.getCompanyId()).ifPresent(company -> {
                        try {
                            notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                                    "Audition Date Modified: " + me.getFullName(),
                                    me.getFullName() + " rescheduled audition for "
                                            + (saved.getRoleName() != null ? saved.getRoleName() : "audition")
                                            + " from " + prevDt + " to " + newDate
                                            + (!startTime.isBlank() ? " at " + startTime : "")
                                            + (reason.isBlank() ? "." : " (Reason: " + reason + ")."));
                        } catch (Exception ignored) {}
                    });
                }
                message = "Audition date updated to " + newDate + ".";
            }
            case "EVENT_BK" -> {
                if (sourceId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event booking id is required.");
                EventProfessionalBooking b = eventBookingRepository.findByIdAndProfessional(sourceId, me)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event booking not found for your account."));
                String st = b.getStatus() == null ? "" : b.getStatus().trim().toUpperCase(Locale.ROOT);
                if (Set.of("CANCELLED", "REJECTED", "COMPLETED").contains(st)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot modify date for a " + st + " booking.");
                }
                LocalDate current = b.getEventDate();
                if (current == null || current.isBefore(today)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Past event bookings cannot be modified.");
                }
                effectiveOldDate = current.toString();
                b.setEventDate(newDate);
                if (!startTime.isBlank()) b.setStartTime(startTime);
                if (!endTime.isBlank()) b.setEndTime(endTime);
                String logLine = LocalDateTime.now().withNano(0) + " - Professional modified date "
                        + current + " -> " + newDate + (reason.isBlank() ? "" : " (" + reason + ")");
                b.setHistoryLog(b.getHistoryLog() == null || b.getHistoryLog().isBlank()
                        ? logLine : b.getHistoryLog() + "\n" + logLine);
                b.setUpdatedAt(LocalDateTime.now());
                EventProfessionalBooking saved = eventBookingRepository.save(b);
                if (availabilitySyncService != null) availabilitySyncService.syncForUser(me);
                if (saved.getOrganizer() != null) {
                    String evName = saved.getEvent() != null && saved.getEvent().getEventName() != null
                            ? saved.getEvent().getEventName() : "Event";
                    vendorNotificationRepository.save(new VendorNotification(
                            saved.getOrganizer(),
                            "Event Date Modified (" + saved.getBookingCode() + ")",
                            me.getFullName() + " updated schedule date for \"" + evName + "\" from "
                                    + effectiveOldDate + " to " + newDate
                                    + (reason.isBlank() ? "." : " (Reason: " + reason + ")."),
                            "PROF_BOOKING_RESCHEDULED",
                            saved.getId()
                    ));
                }
                message = "Event booking date updated to " + newDate + ".";
            }
            case "EVENT_SCH" -> {
                if (eventScheduleRepo == null) {
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Event schedule repository unavailable.");
                }
                if (sourceId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event schedule id is required.");
                com.example.demo.model.EventScheduleItem s = eventScheduleRepo.findById(sourceId)
                        .filter(item -> me.getId().equals(item.getAssignedProfessionalId()))
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event call time not found for your account."));
                LocalDate current = s.getScheduleDate();
                if (current == null || current.isBefore(today)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Past event call times cannot be modified.");
                }
                effectiveOldDate = current.toString();
                s.setScheduleDate(newDate);
                if (!startTime.isBlank()) s.setStartTime(startTime);
                if (!endTime.isBlank()) s.setEndTime(endTime);
                if (!reason.isBlank()) {
                    String line = "[Date changed " + current + " → " + newDate + ": " + reason + "]";
                    s.setDescription(s.getDescription() == null || s.getDescription().isBlank()
                            ? line : s.getDescription().trim() + " " + line);
                }
                eventScheduleRepo.save(s);
                if (availabilitySyncService != null) availabilitySyncService.syncForUser(me);
                if (s.getOrganizer() != null) {
                    String evName = s.getEvent() != null && s.getEvent().getEventName() != null
                            ? s.getEvent().getEventName() : s.getTitle();
                    vendorNotificationRepository.save(new VendorNotification(
                            s.getOrganizer(),
                            "Event Call Time Date Modified",
                            me.getFullName() + " updated call time \"" + s.getTitle() + "\" for \"" + evName + "\" from "
                                    + effectiveOldDate + " to " + newDate
                                    + (reason.isBlank() ? "." : " (Reason: " + reason + ")."),
                            "EVENT_SCHEDULE_RESCHEDULED",
                            s.getId()
                    ));
                }
                message = "Event call time date updated to " + newDate + ".";
            }
            case "MOVIE_OFFER" -> {
                if (sourceId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer id is required.");
                List<Long> artistIds = findAllArtistIdsForUser(me);
                ActorOffer offer = actorOfferRepo.findById(sourceId)
                        .filter(o -> artistIds.contains(o.getArtistId()))
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie offer not found for your account."));
                ArtistContract linked = artistContractRepo.findByOfferId(offer.getId()).orElse(null);
                LocalDate baseOld = oldDate != null ? oldDate
                        : (offer.getShootingStartDate() != null ? offer.getShootingStartDate() : today);
                if (baseOld.isBefore(today)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Past shoot dates cannot be modified.");
                }
                effectiveOldDate = baseOld.toString();
                CastingProject proj = offer.getProjectId() != null ? castingProjectRepo.findById(offer.getProjectId()).orElse(null) : null;
                replaceShootingDateOnOfferAndContract(offer, linked, proj, baseOld, newDate);
                actorOfferRepo.save(offer);
                if (linked != null) artistContractRepo.save(linked);
                if (availabilitySyncService != null) availabilitySyncService.syncForUser(me);
                if (offer.getCompanyId() != null) {
                    final String prevDt = effectiveOldDate;
                    castingCompanyRepo.findById(offer.getCompanyId()).ifPresent(company -> {
                        try {
                            String projTitle = proj != null && proj.getProjectTitle() != null ? proj.getProjectTitle() : offer.getRoleName();
                            notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                                    "Shoot Date Modified: " + me.getFullName(),
                                    me.getFullName() + " updated shooting date for \"" + projTitle + "\" from "
                                            + prevDt + " to " + newDate
                                            + (reason.isBlank() ? "." : " (Reason: " + reason + ")."));
                        } catch (Exception ignored) {}
                    });
                }
                message = "Movie shoot date updated to " + newDate + ".";
            }
            case "MOVIE_CONTRACT" -> {
                if (sourceId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Contract id is required.");
                List<Long> artistIds = findAllArtistIdsForUser(me);
                ArtistContract contract = artistContractRepo.findById(sourceId)
                        .filter(c -> artistIds.contains(c.getArtistId()))
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie contract not found for your account."));
                ActorOffer linkedOffer = contract.getOfferId() != null ? actorOfferRepo.findById(contract.getOfferId()).orElse(null) : null;
                LocalDate baseOld = oldDate != null ? oldDate
                        : (contract.getStartDate() != null ? contract.getStartDate() : today);
                if (baseOld.isBefore(today)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Past shoot dates cannot be modified.");
                }
                effectiveOldDate = baseOld.toString();
                CastingProject proj = contract.getProjectId() != null ? castingProjectRepo.findById(contract.getProjectId()).orElse(null) : null;
                replaceShootingDateOnOfferAndContract(linkedOffer, contract, proj, baseOld, newDate);
                artistContractRepo.save(contract);
                if (linkedOffer != null) actorOfferRepo.save(linkedOffer);
                if (availabilitySyncService != null) availabilitySyncService.syncForUser(me);
                if (contract.getCompanyId() != null) {
                    final String prevDt = effectiveOldDate;
                    castingCompanyRepo.findById(contract.getCompanyId()).ifPresent(company -> {
                        try {
                            String projTitle = proj != null && proj.getProjectTitle() != null ? proj.getProjectTitle() : contract.getRoleName();
                            notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                                    "Shoot Date Modified: " + me.getFullName(),
                                    me.getFullName() + " updated shooting date for \"" + projTitle + "\" from "
                                            + prevDt + " to " + newDate
                                            + (reason.isBlank() ? "." : " (Reason: " + reason + ")."));
                        } catch (Exception ignored) {}
                    });
                }
                message = "Movie shoot date updated to " + newDate + ".";
            }
            case "BRAND_CT" -> {
                if (brandContractRepo == null) {
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Brand contract repository unavailable.");
                }
                if (sourceId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Brand contract id is required.");
                com.talentplatform.brand.model.BrandProfessionalContract c = brandContractRepo.findById(sourceId)
                        .filter(bc -> me.getId().equals(bc.getProfessionalUserId())
                                || (me.getEmail() != null && me.getEmail().equalsIgnoreCase(bc.getProfessionalEmail())))
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand contract not found for your account."));
                LocalDate baseOld = oldDate != null ? oldDate
                        : (c.getStartDate() != null ? c.getStartDate() : today);
                if (baseOld.isBefore(today)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Past brand booking dates cannot be modified.");
                }
                effectiveOldDate = baseOld.toString();
                List<LocalDate> currentDates = extractIsoDates(c.getEventDates());
                if (!currentDates.isEmpty()) {
                    Set<LocalDate> next = new TreeSet<>(currentDates);
                    next.remove(baseOld);
                    next.add(newDate);
                    List<LocalDate> sorted = new ArrayList<>(next);
                    c.setEventDates(sorted.stream().map(LocalDate::toString).collect(Collectors.joining(", ")));
                    c.setStartDate(sorted.get(0));
                    c.setEndDate(sorted.get(sorted.size() - 1));
                } else if (c.getStartDate() != null && (c.getEndDate() == null || c.getEndDate().equals(c.getStartDate()))) {
                    c.setStartDate(newDate);
                    c.setEndDate(newDate);
                } else if (c.getStartDate() != null) {
                    LocalDate end = c.getEndDate() != null && !c.getEndDate().isBefore(c.getStartDate())
                            ? c.getEndDate() : c.getStartDate();
                    Set<LocalDate> next = new TreeSet<>(expandLocalDateRange(c.getStartDate(), end, 45));
                    next.remove(baseOld);
                    next.add(newDate);
                    List<LocalDate> sorted = new ArrayList<>(next);
                    c.setEventDates(sorted.stream().map(LocalDate::toString).collect(Collectors.joining(", ")));
                    c.setStartDate(sorted.get(0));
                    c.setEndDate(sorted.get(sorted.size() - 1));
                } else {
                    c.setStartDate(newDate);
                    c.setEndDate(newDate);
                }
                brandContractRepo.save(c);
                if (availabilitySyncService != null) availabilitySyncService.syncForUser(me);
                if (brandNotificationRepo != null && c.getBrandId() != null) {
                    com.talentplatform.brand.model.Notification bn = new com.talentplatform.brand.model.Notification();
                    bn.setBrandId(c.getBrandId());
                    bn.setType("SCHEDULE_DATE_CHANGED");
                    bn.setMessage(me.getFullName() + " updated the schedule date for contract \""
                            + (c.getTitle() != null ? c.getTitle() : c.getContractCode())
                            + "\" from " + effectiveOldDate + " to " + newDate
                            + (reason.isBlank() ? "." : " (Reason: " + reason + ")."));
                    brandNotificationRepo.save(bn);
                }
                message = "Brand contract date updated to " + newDate + ".";
            }
            case "BRAND_DH", "BRAND_CP", "BRAND_HR", "BRAND_PITCH" -> {
                if (oldDate == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current date is required.");
                }
                Long notifyBrandId = null;
                UserAccount notifyBrandUser = null;
                String itemLabel = fallbackLabel.isBlank() ? "Brand Collaboration" : fallbackLabel;
                if ("BRAND_DH".equals(sourceType)) {
                    if (directContractRepo == null || sourceId == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Direct contract not found.");
                    com.talentplatform.brand.model.DirectContract dc = directContractRepo.findById(sourceId)
                            .filter(x -> me.getId().equals(x.getProfessionalId()))
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Direct contract not found for your account."));
                    notifyBrandId = dc.getBrandId();
                } else if ("BRAND_CP".equals(sourceType)) {
                    if (campaignParticipantRepo == null || sourceId == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign booking not found.");
                    com.example.demo.model.CampaignParticipant cp = campaignParticipantRepo.findById(sourceId)
                            .filter(x -> x.getProfessional() != null && me.getId().equals(x.getProfessional().getId()))
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign booking not found for your account."));
                    notifyBrandUser = cp.getBrand();
                    if (cp.getCampaign() != null && cp.getCampaign().getTitle() != null) itemLabel = cp.getCampaign().getTitle();
                } else if ("BRAND_HR".equals(sourceType)) {
                    if (sourceId == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand invitation not found.");
                    Optional<TalentProfile> tp = me.getEmail() != null ? talentRepo.findByAccountEmailIgnoreCase(me.getEmail().trim()) : Optional.empty();
                    if (tp.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Talent profile not found.");
                    HireRequest hr = hireRequestRepo.findById(sourceId)
                            .filter(x -> tp.get().getId().equals(x.getTalentId()))
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand hire booking not found for your account."));
                    notifyBrandId = hr.getBrandId();
                    if (hr.getCampaignTitle() != null && !hr.getCampaignTitle().isBlank()) itemLabel = hr.getCampaignTitle();
                } else {
                    if (brandCampaignPitchRepo == null || sourceId == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign pitch not found.");
                    com.talentplatform.brand.model.BrandCampaignPitch pitch = brandCampaignPitchRepo.findById(sourceId)
                            .filter(x -> me.getId().equals(x.getApplicantUserId()))
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign pitch booking not found for your account."));
                    notifyBrandId = pitch.getBrandId();
                    if (pitch.getCampaignTitle() != null && !pitch.getCampaignTitle().isBlank()) itemLabel = pitch.getCampaignTitle();
                }
                String movedLabel = "Booked (Brand Shoot): " + itemLabel
                        + " (Rescheduled from " + oldDate + (reason.isBlank() ? "" : " — " + reason) + ")";
                if (availabilitySyncService != null) {
                    if (!newDate.equals(oldDate)) {
                        availabilitySyncService.suppressSingleSourceOnDate(me, oldDate, sourceType + ":" + sourceId, reason);
                    }
                    availabilitySyncService.addExtraBookingNoteOnDate(me, newDate, movedLabel);
                }
                if (brandNotificationRepo != null && notifyBrandId != null) {
                    com.talentplatform.brand.model.Notification bn = new com.talentplatform.brand.model.Notification();
                    bn.setBrandId(notifyBrandId);
                    bn.setType("SCHEDULE_DATE_CHANGED");
                    bn.setMessage(me.getFullName() + " updated their personal schedule date for \"" + itemLabel
                            + "\" from " + effectiveOldDate + " to " + newDate
                            + (reason.isBlank() ? "." : " (Reason: " + reason + ")."));
                    brandNotificationRepo.save(bn);
                } else if (notifyBrandUser != null) {
                    vendorNotificationRepository.save(new VendorNotification(
                            notifyBrandUser,
                            "Schedule Date Changed",
                            me.getFullName() + " updated their schedule date for \"" + itemLabel
                                    + "\" from " + effectiveOldDate + " to " + newDate
                                    + (reason.isBlank() ? "." : " (Reason: " + reason + ")."),
                            "SCHEDULE_DATE_CHANGED",
                            sourceId
                    ));
                }
                message = "Your brand booking date moved to " + newDate + " and the brand was notified.";
            }
            case "CAL_BLOCK" -> {
                if (oldDate == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current blocked date is required.");
                }
                Optional<ProfessionalAvailability> existingOpt = availabilityRepository.findByUserAndAvailableDate(me, oldDate);
                String existingNote = existingOpt.map(ProfessionalAvailability::getNote).orElse(fallbackLabel);
                String finalNote = !reason.isBlank() ? reason : (existingNote == null || existingNote.isBlank() ? "Busy / Blocked" : existingNote);
                if (availabilitySyncService != null) {
                    if (!newDate.equals(oldDate)) {
                        Map<String, Object> targetCheck = availabilitySyncService.checkAvailabilityOnDate(me, newDate);
                        if (Boolean.TRUE.equals(targetCheck.get("booked"))) {
                            throw new ResponseStatusException(HttpStatus.CONFLICT,
                                    "Cannot move block onto " + newDate + " — you already have a booking: " + targetCheck.get("note"));
                        }
                        availabilitySyncService.deleteOrClearAvailability(me, oldDate);
                    }
                    availabilitySyncService.markManualAvailability(me, newDate, "BLOCKED", finalNote);
                } else {
                    if (!newDate.equals(oldDate)) existingOpt.ifPresent(availabilityRepository::delete);
                    ProfessionalAvailability target = availabilityRepository.findByUserAndAvailableDate(me, newDate)
                            .orElseGet(ProfessionalAvailability::new);
                    target.setUser(me);
                    target.setAvailableDate(newDate);
                    target.setStatus("BLOCKED");
                    target.setNote(finalNote);
                    availabilityRepository.save(target);
                    syncAvailabilityLabelFromCalendar(me);
                }
                message = "Calendar block moved to " + newDate + ".";
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported schedule item type: " + sourceType);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("updated", updated);
        resp.put("action", "MODIFY_DATE");
        resp.put("sourceType", sourceType);
        resp.put("sourceId", sourceId);
        resp.put("oldDate", effectiveOldDate);
        resp.put("newDate", newDate.toString());
        resp.put("message", message);
        return resp;
    }

    private Map<String, Object> cancelSingleScheduleItem(
            UserAccount me,
            LocalDate today,
            String sourceType,
            Long sourceId,
            LocalDate oldDate,
            String reason,
            String fallbackLabel
    ) {
        String effectiveOldDate = oldDate != null ? oldDate.toString() : "";
        String message;
        switch (sourceType) {
            case "SHOOT" -> {
                if (sourceId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Shoot schedule id is required.");
                Set<Long> myArtistIds = new HashSet<>(findAllArtistIdsForUser(me));
                ProductionScheduleItem item = shootScheduleRepo.findById(sourceId)
                        .filter(s -> s.getAssignedArtists() != null && s.getAssignedArtists().stream().anyMatch(a -> myArtistIds.contains(a.getId())))
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shoot schedule not found for your account."));
                LocalDate current = item.getScheduleDate();
                if (current == null || current.isBefore(today)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Past shoot schedules cannot be cancelled.");
                }
                effectiveOldDate = current.toString();
                if (item.getAssignedArtists().size() > 1) {
                    item.getAssignedArtists().removeIf(a -> myArtistIds.contains(a.getId()));
                } else {
                    item.setStatus("CANCELLED");
                }
                String noteLine = "[Cancelled attendance on " + current + " by " + me.getFullName()
                        + (reason.isBlank() ? "" : ": " + reason) + "]";
                item.setSceneNotes(item.getSceneNotes() == null || item.getSceneNotes().isBlank()
                        ? noteLine : item.getSceneNotes().trim() + "\n" + noteLine);
                shootScheduleRepo.save(item);
                if (availabilitySyncService != null) availabilitySyncService.syncForUser(me);
                if (item.getCompanyId() != null) {
                    final String dt = effectiveOldDate;
                    castingCompanyRepo.findById(item.getCompanyId()).ifPresent(company -> {
                        try {
                            String projTitle = item.getProject() != null && item.getProject().getProjectTitle() != null
                                    ? item.getProject().getProjectTitle() : "Production Shoot";
                            notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                                    "Shoot Cancelled: " + me.getFullName(),
                                    me.getFullName() + " cancelled their shoot slot for \"" + projTitle + "\" on " + dt
                                            + (reason.isBlank() ? "." : " (Reason: " + reason + ")."));
                        } catch (Exception ignored) {}
                    });
                }
                message = "Shoot removed from " + effectiveOldDate + ". Other programs on that date remain unchanged.";
            }
            case "AUDITION" -> {
                if (sourceId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Audition id is required.");
                List<Long> artistIds = findAllArtistIdsForUser(me);
                AuditionSchedule schedule = auditionRepo.findById(sourceId)
                        .filter(s -> artistIds.contains(s.getArtistId()))
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audition schedule not found for your account."));
                LocalDate current = schedule.getAuditionDate();
                if (current == null || current.isBefore(today)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Past auditions cannot be cancelled.");
                }
                effectiveOldDate = current.toString();
                schedule.setStatus("CANCELLED");
                if (!reason.isBlank()) schedule.setRescheduleReason(reason);
                schedule.setUpdatedAt(LocalDateTime.now());
                AuditionSchedule saved = auditionRepo.save(schedule);
                if (saved.getCompanyId() != null) {
                    final String dt = effectiveOldDate;
                    castingCompanyRepo.findById(saved.getCompanyId()).ifPresent(company -> {
                        try {
                            notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                                    "Audition Cancelled: " + me.getFullName(),
                                    me.getFullName() + " cancelled audition for "
                                            + (saved.getRoleName() != null ? saved.getRoleName() : "audition")
                                            + " on " + dt + (reason.isBlank() ? "." : " (Reason: " + reason + ")."));
                        } catch (Exception ignored) {}
                    });
                }
                message = "Audition cancelled on " + effectiveOldDate + ". Other programs on that date remain unchanged.";
            }
            case "EVENT_BK" -> {
                if (sourceId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event booking id is required.");
                EventProfessionalBooking b = eventBookingRepository.findByIdAndProfessional(sourceId, me)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event booking not found for your account."));
                LocalDate current = b.getEventDate();
                if (current == null || current.isBefore(today)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Past event bookings cannot be cancelled.");
                }
                effectiveOldDate = current.toString();
                b.setStatus("CANCELLED");
                String logLine = LocalDateTime.now().withNano(0) + " - Professional cancelled event on " + current
                        + (reason.isBlank() ? "" : " (" + reason + ")");
                b.setHistoryLog(b.getHistoryLog() == null || b.getHistoryLog().isBlank()
                        ? logLine : b.getHistoryLog() + "\n" + logLine);
                b.setUpdatedAt(LocalDateTime.now());
                EventProfessionalBooking saved = eventBookingRepository.save(b);
                if (availabilitySyncService != null) availabilitySyncService.syncForUser(me);
                if (saved.getOrganizer() != null) {
                    String evName = saved.getEvent() != null && saved.getEvent().getEventName() != null
                            ? saved.getEvent().getEventName() : "Event";
                    vendorNotificationRepository.save(new VendorNotification(
                            saved.getOrganizer(),
                            "Event Booking Cancelled (" + saved.getBookingCode() + ")",
                            me.getFullName() + " cancelled event \"" + evName + "\" on " + effectiveOldDate
                                    + (reason.isBlank() ? "." : " (Reason: " + reason + ")."),
                            "PROF_BOOKING_CANCELLED",
                            saved.getId()
                    ));
                }
                message = "Event booking cancelled on " + effectiveOldDate + ". Other programs on that date remain unchanged.";
            }
            case "EVENT_SCH" -> {
                if (eventScheduleRepo == null || sourceId == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event schedule id is required.");
                }
                com.example.demo.model.EventScheduleItem s = eventScheduleRepo.findById(sourceId)
                        .filter(item -> me.getId().equals(item.getAssignedProfessionalId()))
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event call time not found for your account."));
                LocalDate current = s.getScheduleDate();
                if (current == null || current.isBefore(today)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Past event call times cannot be cancelled.");
                }
                effectiveOldDate = current.toString();
                s.setStatus("CANCELLED");
                if (!reason.isBlank()) {
                    String line = "[Cancelled on " + current + ": " + reason + "]";
                    s.setDescription(s.getDescription() == null || s.getDescription().isBlank()
                            ? line : s.getDescription().trim() + " " + line);
                }
                eventScheduleRepo.save(s);
                if (availabilitySyncService != null) availabilitySyncService.syncForUser(me);
                if (s.getOrganizer() != null) {
                    vendorNotificationRepository.save(new VendorNotification(
                            s.getOrganizer(),
                            "Event Call Time Cancelled",
                            me.getFullName() + " cancelled call time \"" + s.getTitle() + "\" on " + effectiveOldDate
                                    + (reason.isBlank() ? "." : " (Reason: " + reason + ")."),
                            "EVENT_SCHEDULE_CANCELLED",
                            s.getId()
                    ));
                }
                message = "Event call time cancelled on " + effectiveOldDate + ". Other programs on that date remain unchanged.";
            }
            case "MOVIE_OFFER", "MOVIE_CONTRACT" -> {
                if (sourceId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Movie booking id is required.");
                List<Long> artistIds = findAllArtistIdsForUser(me);
                ActorOffer offer;
                ArtistContract contract;
                if ("MOVIE_OFFER".equals(sourceType)) {
                    offer = actorOfferRepo.findById(sourceId)
                            .filter(o -> artistIds.contains(o.getArtistId()))
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie offer not found for your account."));
                    contract = artistContractRepo.findByOfferId(offer.getId()).orElse(null);
                } else {
                    contract = artistContractRepo.findById(sourceId)
                            .filter(c -> artistIds.contains(c.getArtistId()))
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie contract not found for your account."));
                    offer = contract.getOfferId() != null ? actorOfferRepo.findById(contract.getOfferId()).orElse(null) : null;
                }
                LocalDate targetDt = oldDate != null ? oldDate
                        : (offer != null && offer.getShootingStartDate() != null ? offer.getShootingStartDate()
                            : (contract != null && contract.getStartDate() != null ? contract.getStartDate() : today));
                if (targetDt.isBefore(today)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Past shoot dates cannot be cancelled.");
                }
                effectiveOldDate = targetDt.toString();
                CastingProject proj = (offer != null && offer.getProjectId() != null)
                        ? castingProjectRepo.findById(offer.getProjectId()).orElse(null)
                        : (contract != null && contract.getProjectId() != null ? castingProjectRepo.findById(contract.getProjectId()).orElse(null) : null);
                boolean removedFromList = removeDateFromOfferAndContract(offer, contract, proj, targetDt);
                if (offer != null) actorOfferRepo.save(offer);
                if (contract != null) artistContractRepo.save(contract);
                if (!removedFromList && availabilitySyncService != null) {
                    availabilitySyncService.suppressSingleSourceOnDate(me, targetDt, sourceType + ":" + sourceId, reason);
                } else if (availabilitySyncService != null) {
                    availabilitySyncService.syncForUser(me);
                }
                Long compId = offer != null ? offer.getCompanyId() : (contract != null ? contract.getCompanyId() : null);
                if (compId != null) {
                    final String dt = effectiveOldDate;
                    castingCompanyRepo.findById(compId).ifPresent(company -> {
                        try {
                            String projTitle = proj != null && proj.getProjectTitle() != null ? proj.getProjectTitle() : "Movie Shoot";
                            notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                                    "Shoot Date Cancelled: " + me.getFullName(),
                                    me.getFullName() + " cancelled their shoot slot for \"" + projTitle + "\" on " + dt
                                            + (reason.isBlank() ? "." : " (Reason: " + reason + ")."));
                        } catch (Exception ignored) {}
                    });
                }
                message = "Movie shoot removed from " + effectiveOldDate + ". Other programs on that date remain unchanged.";
            }
            case "BRAND_CT" -> {
                if (brandContractRepo == null || sourceId == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Brand contract id is required.");
                }
                com.talentplatform.brand.model.BrandProfessionalContract c = brandContractRepo.findById(sourceId)
                        .filter(bc -> me.getId().equals(bc.getProfessionalUserId())
                                || (me.getEmail() != null && me.getEmail().equalsIgnoreCase(bc.getProfessionalEmail())))
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand contract not found for your account."));
                LocalDate targetDt = oldDate != null ? oldDate : (c.getStartDate() != null ? c.getStartDate() : today);
                if (targetDt.isBefore(today)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Past brand dates cannot be cancelled.");
                }
                effectiveOldDate = targetDt.toString();
                Set<LocalDate> currentDates = new TreeSet<>(extractIsoDates(c.getEventDates()));
                if (currentDates.isEmpty() && c.getStartDate() != null) {
                    LocalDate end = c.getEndDate() != null && !c.getEndDate().isBefore(c.getStartDate())
                            ? c.getEndDate() : c.getStartDate();
                    currentDates.addAll(expandLocalDateRange(c.getStartDate(), end, 45));
                }
                if (currentDates.size() >= 2 && currentDates.remove(targetDt)) {
                    List<LocalDate> sorted = new ArrayList<>(currentDates);
                    c.setEventDates(sorted.stream().map(LocalDate::toString).collect(Collectors.joining(", ")));
                    c.setStartDate(sorted.get(0));
                    c.setEndDate(sorted.get(sorted.size() - 1));
                    brandContractRepo.save(c);
                    if (availabilitySyncService != null) availabilitySyncService.syncForUser(me);
                } else if (availabilitySyncService != null) {
                    availabilitySyncService.suppressSingleSourceOnDate(me, targetDt, "BRAND_CT:" + sourceId, reason);
                }
                if (brandNotificationRepo != null && c.getBrandId() != null) {
                    com.talentplatform.brand.model.Notification bn = new com.talentplatform.brand.model.Notification();
                    bn.setBrandId(c.getBrandId());
                    bn.setType("SCHEDULE_DATE_CANCELLED");
                    bn.setMessage(me.getFullName() + " cancelled their schedule date on " + effectiveOldDate
                            + " for contract \"" + (c.getTitle() != null ? c.getTitle() : c.getContractCode()) + "\""
                            + (reason.isBlank() ? "." : " (Reason: " + reason + ")."));
                    brandNotificationRepo.save(bn);
                }
                message = "Brand booking removed from " + effectiveOldDate + ". Other programs on that date remain unchanged.";
            }
            case "BRAND_DH", "BRAND_CP", "BRAND_HR", "BRAND_PITCH" -> {
                if (oldDate == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current date is required.");
                Long notifyBrandId = null;
                UserAccount notifyBrandUser = null;
                String itemLabel = fallbackLabel.isBlank() ? "Brand Collaboration" : fallbackLabel;
                if ("BRAND_DH".equals(sourceType) && directContractRepo != null && sourceId != null) {
                    notifyBrandId = directContractRepo.findById(sourceId)
                            .filter(x -> me.getId().equals(x.getProfessionalId()))
                            .map(com.talentplatform.brand.model.DirectContract::getBrandId)
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Direct contract not found for your account."));
                } else if ("BRAND_CP".equals(sourceType) && campaignParticipantRepo != null && sourceId != null) {
                    com.example.demo.model.CampaignParticipant cp = campaignParticipantRepo.findById(sourceId)
                            .filter(x -> x.getProfessional() != null && me.getId().equals(x.getProfessional().getId()))
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign booking not found for your account."));
                    notifyBrandUser = cp.getBrand();
                    if (cp.getCampaign() != null && cp.getCampaign().getTitle() != null) itemLabel = cp.getCampaign().getTitle();
                } else if ("BRAND_HR".equals(sourceType) && sourceId != null) {
                    Optional<TalentProfile> tp = me.getEmail() != null ? talentRepo.findByAccountEmailIgnoreCase(me.getEmail().trim()) : Optional.empty();
                    if (tp.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Talent profile not found.");
                    HireRequest hr = hireRequestRepo.findById(sourceId)
                            .filter(x -> tp.get().getId().equals(x.getTalentId()))
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand hire booking not found for your account."));
                    notifyBrandId = hr.getBrandId();
                    if (hr.getCampaignTitle() != null && !hr.getCampaignTitle().isBlank()) itemLabel = hr.getCampaignTitle();
                } else if ("BRAND_PITCH".equals(sourceType) && brandCampaignPitchRepo != null && sourceId != null) {
                    com.talentplatform.brand.model.BrandCampaignPitch pitch = brandCampaignPitchRepo.findById(sourceId)
                            .filter(x -> me.getId().equals(x.getApplicantUserId()))
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign pitch booking not found for your account."));
                    notifyBrandId = pitch.getBrandId();
                    if (pitch.getCampaignTitle() != null && !pitch.getCampaignTitle().isBlank()) itemLabel = pitch.getCampaignTitle();
                } else {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand booking not found.");
                }
                if (availabilitySyncService != null) {
                    availabilitySyncService.suppressSingleSourceOnDate(me, oldDate, sourceType + ":" + sourceId, reason);
                }
                if (brandNotificationRepo != null && notifyBrandId != null) {
                    com.talentplatform.brand.model.Notification bn = new com.talentplatform.brand.model.Notification();
                    bn.setBrandId(notifyBrandId);
                    bn.setType("SCHEDULE_DATE_CANCELLED");
                    bn.setMessage(me.getFullName() + " cancelled their personal schedule slot for \"" + itemLabel
                            + "\" on " + effectiveOldDate + (reason.isBlank() ? "." : " (Reason: " + reason + ")."));
                    brandNotificationRepo.save(bn);
                } else if (notifyBrandUser != null) {
                    vendorNotificationRepository.save(new VendorNotification(
                            notifyBrandUser,
                            "Schedule Slot Cancelled",
                            me.getFullName() + " cancelled their schedule slot for \"" + itemLabel
                                    + "\" on " + effectiveOldDate + (reason.isBlank() ? "." : " (Reason: " + reason + ")."),
                            "SCHEDULE_DATE_CANCELLED",
                            sourceId
                    ));
                }
                message = "Brand booking removed from " + effectiveOldDate + ". Other programs on that date remain unchanged.";
            }
            case "CAL_BLOCK" -> {
                if (oldDate == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current blocked date is required.");
                if (availabilitySyncService != null) {
                    availabilitySyncService.deleteOrClearAvailability(me, oldDate);
                } else {
                    availabilityRepository.findByUserAndAvailableDate(me, oldDate).ifPresent(availabilityRepository::delete);
                    syncAvailabilityLabelFromCalendar(me);
                }
                message = "Calendar block removed from " + effectiveOldDate + ".";
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported schedule item type: " + sourceType);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("updated", true);
        resp.put("action", "CANCEL");
        resp.put("sourceType", sourceType);
        resp.put("sourceId", sourceId);
        resp.put("oldDate", effectiveOldDate);
        resp.put("newDate", "");
        resp.put("message", message);
        return resp;
    }

    private boolean removeDateFromOfferAndContract(ActorOffer offer, ArtistContract contract, CastingProject project, LocalDate removeDt) {
        Set<LocalDate> dates = new TreeSet<>();
        if (offer != null && offer.getSelectedShootingDates() != null && !offer.getSelectedShootingDates().isBlank()) {
            dates.addAll(extractIsoDates(offer.getSelectedShootingDates()));
        } else if (contract != null && contract.getSelectedShootingDates() != null && !contract.getSelectedShootingDates().isBlank()) {
            dates.addAll(extractIsoDates(contract.getSelectedShootingDates()));
        } else {
            LocalDate start = offer != null ? offer.getShootingStartDate() : null;
            LocalDate end = offer != null ? offer.getShootingEndDate() : null;
            if (start == null && contract != null) { start = contract.getStartDate(); end = contract.getEndDate(); }
            if (start == null && project != null) { start = project.getShootingStartDate(); end = project.getShootingEndDate(); }
            if (start != null) dates.addAll(expandLocalDateRange(start, end, 60));
        }
        if (dates.size() < 2 || !dates.remove(removeDt)) {
            return false;
        }
        List<LocalDate> sorted = new ArrayList<>(dates);
        String joined = sorted.stream().map(LocalDate::toString).collect(Collectors.joining(", "));
        if (offer != null) {
            offer.setSelectedShootingDates(joined);
            offer.setShootingDates(joined);
            offer.setShootingStartDate(sorted.get(0));
            offer.setShootingEndDate(sorted.get(sorted.size() - 1));
            offer.setUpdatedAt(LocalDateTime.now());
        }
        if (contract != null) {
            contract.setSelectedShootingDates(joined);
            contract.setShootingDates(joined);
            contract.setStartDate(sorted.get(0));
            contract.setEndDate(sorted.get(sorted.size() - 1));
        }
        return true;
    }

    private static String pickSourceKeyToken(String rawKeys, String preferredCategory) {
        if (rawKeys == null || rawKeys.isBlank()) return null;
        String[] tokens = rawKeys.split("\\|");
        for (String t : tokens) {
            String trimmed = t.trim();
            if (trimmed.isEmpty()) continue;
            String up = trimmed.toUpperCase(Locale.ROOT);
            if ("MOVIE".equals(preferredCategory) && (up.startsWith("SHOOT:") || up.startsWith("MOVIE_OFFER:") || up.startsWith("MOVIE_CONTRACT:"))) {
                return trimmed;
            }
            if ("EVENT".equals(preferredCategory) && (up.startsWith("EVENT_BK:") || up.startsWith("EVENT_SCH:"))) {
                return trimmed;
            }
            if ("BRAND".equals(preferredCategory) && up.startsWith("BRAND_")) {
                return trimmed;
            }
        }
        return tokens[0].trim();
    }

    private void replaceShootingDateOnOfferAndContract(ActorOffer offer, ArtistContract contract, CastingProject project,
                                                       LocalDate oldDate, LocalDate newDate) {
        Set<LocalDate> dates = new TreeSet<>();
        if (offer != null && offer.getSelectedShootingDates() != null && !offer.getSelectedShootingDates().isBlank()) {
            dates.addAll(extractIsoDates(offer.getSelectedShootingDates()));
        } else if (contract != null && contract.getSelectedShootingDates() != null && !contract.getSelectedShootingDates().isBlank()) {
            dates.addAll(extractIsoDates(contract.getSelectedShootingDates()));
        } else {
            LocalDate start = offer != null ? offer.getShootingStartDate() : null;
            LocalDate end = offer != null ? offer.getShootingEndDate() : null;
            if (start == null && contract != null) { start = contract.getStartDate(); end = contract.getEndDate(); }
            if (start == null && project != null) { start = project.getShootingStartDate(); end = project.getShootingEndDate(); }
            if (start != null) dates.addAll(expandLocalDateRange(start, end, 60));
        }
        dates.remove(oldDate);
        dates.add(newDate);
        List<LocalDate> sorted = new ArrayList<>(dates);
        String joined = sorted.stream().map(LocalDate::toString).collect(Collectors.joining(", "));
        LocalDate min = sorted.get(0);
        LocalDate max = sorted.get(sorted.size() - 1);
        if (offer != null) {
            offer.setSelectedShootingDates(joined);
            offer.setShootingDates(joined);
            offer.setShootingStartDate(min);
            offer.setShootingEndDate(max);
            offer.setUpdatedAt(LocalDateTime.now());
        }
        if (contract != null) {
            contract.setSelectedShootingDates(joined);
            contract.setShootingDates(joined);
            contract.setStartDate(min);
            contract.setEndDate(max);
        }
    }

    private static List<LocalDate> extractIsoDates(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        List<LocalDate> out = new ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{4}-\\d{2}-\\d{2})").matcher(raw);
        while (m.find()) {
            try { out.add(LocalDate.parse(m.group(1))); } catch (Exception ignored) {}
        }
        return out.stream().distinct().sorted().toList();
    }

    private static List<LocalDate> expandLocalDateRange(LocalDate start, LocalDate end, int maxDays) {
        if (start == null) return List.of();
        LocalDate effEnd = (end == null || end.isBefore(start)) ? start : end;
        List<LocalDate> list = new ArrayList<>();
        LocalDate cursor = start;
        int guard = 0;
        while (!cursor.isAfter(effEnd) && guard < maxDays) {
            list.add(cursor);
            cursor = cursor.plusDays(1);
            guard++;
        }
        return list;
    }

    private void syncAvailabilityLabelFromCalendar(UserAccount me) {
        List<ProfessionalAvailability> dates = availabilityRepository.findByUserOrderByAvailableDateAsc(me);
        me.setAvailabilityLabel(computeAvailabilityLabelFromCalendar(dates));
        userAccountRepository.save(me);
    }

    private String computeAvailabilityLabelFromCalendar(List<ProfessionalAvailability> dates) {
        LocalDate today = LocalDate.now();
        List<LocalDate> avail = dates.stream()
                .filter(d -> d.getAvailableDate() != null && !d.getAvailableDate().isBefore(today))
                .filter(d -> "AVAILABLE".equalsIgnoreCase(d.getStatus()))
                .map(ProfessionalAvailability::getAvailableDate)
                .sorted()
                .toList();
        List<LocalDate> blocked = dates.stream()
                .filter(d -> d.getAvailableDate() != null && !d.getAvailableDate().isBefore(today))
                .filter(d -> !"AVAILABLE".equalsIgnoreCase(d.getStatus()))
                .map(ProfessionalAvailability::getAvailableDate)
                .sorted()
                .toList();
        boolean todayBlocked = blocked.stream().anyMatch(d -> d.equals(today));
        if (!avail.isEmpty()) {
            LocalDate nextAvail = avail.get(0);
            String plural = avail.size() == 1 ? "" : "s";
            if (!todayBlocked && !nextAvail.isAfter(today.plusDays(7))) {
                return "Available immediately (" + avail.size() + " open date" + plural + ")";
            }
            return "Available from " + nextAvail + " (" + avail.size() + " open date" + plural + ")";
        }
        if (!blocked.isEmpty()) {
            String plural = blocked.size() == 1 ? "" : "s";
            return "Currently booked (" + blocked.size() + " blocked date" + plural + ")";
        }
        return "No dates marked in calendar";
    }

    @GetMapping("/audition-invitations")
    public List<Map<String, Object>> auditionInvitations(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        List<Long> artistIds = findAllArtistIdsForUser(me);
        if (artistIds.isEmpty()) return List.of();

        Map<Long, CastingProject> projects = castingProjectRepo.findAll().stream()
                .collect(Collectors.toMap(CastingProject::getId, Function.identity()));
        Map<Long, CastingCompany> companies = castingCompanyRepo.findAll().stream()
                .collect(Collectors.toMap(CastingCompany::getId, Function.identity()));
        Map<Long, ProjectApplication> appsById = artistIds.stream()
                .flatMap(aid -> applicationRepo.findByArtistIdOrderByAppliedAtDesc(aid).stream())
                .collect(Collectors.toMap(ProjectApplication::getId, Function.identity(), (a, b) -> a));
        Map<Long, ProjectApplication> appsByProjectId = appsById.values().stream()
                .filter(pa -> pa.getProjectId() != null)
                .collect(Collectors.toMap(ProjectApplication::getProjectId, Function.identity(), (a, b) -> a));

        return artistIds.stream()
                .flatMap(aid -> auditionRepo.findByArtistIdOrderByAuditionDateAscIdDesc(aid).stream())
                .sorted(Comparator.comparing(
                        (AuditionSchedule s) -> s.getCreatedAt() != null ? s.getCreatedAt() : s.getUpdatedAt(),
                        Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(AuditionSchedule::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(s -> {
                    CastingProject proj = projects.get(s.getProjectId());
                    CastingCompany studio = companies.get(s.getCompanyId());
                    ProjectApplication linkedApp = s.getApplicationId() != null
                            ? appsById.get(s.getApplicationId())
                            : appsByProjectId.get(s.getProjectId());
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", s.getId());
                    m.put("projectId", s.getProjectId());
                    m.put("applicationId", linkedApp != null ? linkedApp.getId() : s.getApplicationId());
                    m.put("companyId", s.getCompanyId());
                    m.put("title", proj != null ? proj.getProjectTitle() : "Studio Audition");
                    m.put("projectType", proj != null && proj.getProjectType() != null ? proj.getProjectType() : "Movie");
                    m.put("roleName", s.getRoleName() != null ? s.getRoleName() : (proj != null ? proj.getTargetCategory() : "Cast"));
                    m.put("studioName", studio != null ? studio.getCompanyName() : "Casting Studio");
                    // Resolve actor payment budget from Face Request character (or project budget if non-confidential)
                    java.math.BigDecimal actorBudgetAmt = null;
                    String actorBudgetNote = null;
                    if (frCharRepo != null && proj != null && proj.getSourceFaceRequestId() != null) {
                        String targetRole = (linkedApp != null && linkedApp.getAssignedRole() != null && !linkedApp.getAssignedRole().isBlank())
                                ? linkedApp.getAssignedRole() : s.getRoleName();
                        List<com.example.demo.model.CastingCharacter> frChars =
                                frCharRepo.findByFaceRequestIdOrderByIdAsc(proj.getSourceFaceRequestId());
                        com.example.demo.model.CastingCharacter matched = frChars.stream()
                                .filter(c -> targetRole != null && c.getName() != null
                                        && c.getName().trim().equalsIgnoreCase(targetRole.trim()))
                                .findFirst()
                                .orElse(frChars.size() == 1 ? frChars.get(0) : null);
                        if (matched != null) {
                            actorBudgetAmt = matched.getBudgetPerActor();
                            actorBudgetNote = matched.getBudgetNote();
                        }
                    }
                    String projBudgetStr = proj != null && proj.getBudget() != null ? proj.getBudget().trim() : "";
                    if (actorBudgetAmt != null && actorBudgetAmt.compareTo(java.math.BigDecimal.ZERO) > 0) {
                        m.put("actorPaymentBudget", actorBudgetAmt);
                        m.put("actorPaymentBudgetLabel", "₹" + String.format(java.util.Locale.ENGLISH, "%,.0f", actorBudgetAmt));
                    } else if (!projBudgetStr.isEmpty() && !projBudgetStr.toLowerCase(java.util.Locale.ROOT).contains("confidential")) {
                        m.put("actorPaymentBudgetLabel", projBudgetStr);
                    }
                    if (actorBudgetNote != null && !actorBudgetNote.isBlank()) {
                        m.put("actorPaymentBudgetNote", actorBudgetNote);
                    }
                    m.put("paymentBasis", proj != null && proj.getPaymentBasis() != null ? proj.getPaymentBasis() : "Per project");
                    m.put("auditionMode", s.getAuditionMode());
                    m.put("auditionDate", s.getAuditionDate() != null ? s.getAuditionDate().toString() : "");
                    m.put("auditionTime", s.getAuditionTime());
                    m.put("locationOrLink", s.getLocationOrLink() == null ? "" : s.getLocationOrLink());
                    m.put("message", s.getInvitationMessage() == null ? "" : s.getInvitationMessage());
                    m.put("auditionVideoUrl", s.getAuditionVideoUrl() == null ? "" : s.getAuditionVideoUrl());
                    m.put("rescheduleRequestedDate", s.getRescheduleRequestedDate() != null ? s.getRescheduleRequestedDate().toString() : "");
                    m.put("rescheduleRequestedTime", s.getRescheduleRequestedTime() == null ? "" : s.getRescheduleRequestedTime());
                    m.put("rescheduleReason", s.getRescheduleReason() == null ? "" : s.getRescheduleReason());
                    m.put("shareEvaluationWithActor", s.isShareEvaluationWithActor());
                    if (s.isShareEvaluationWithActor()) {
                        m.put("rating", s.getRating());
                        m.put("feedback", s.getFeedback() == null ? "" : s.getFeedback());
                    }
                    m.put("status", s.getStatus());
                    m.put("applicationStatus", linkedApp != null && linkedApp.getStatus() != null ? linkedApp.getStatus() : "");
                    m.put("assignedRole", linkedApp != null && linkedApp.getAssignedRole() != null ? linkedApp.getAssignedRole() : "");
                    m.put("backupCandidate", linkedApp != null && linkedApp.isBackupCandidate());
                    m.put("projectStatus", proj != null && proj.getStatus() != null ? proj.getStatus() : "");
                    m.put("projectStage", proj != null && proj.getProjectStage() != null ? proj.getProjectStage() : "");
                    java.time.LocalDateTime invitedTs = s.getCreatedAt() != null ? s.getCreatedAt() : s.getUpdatedAt();
                    m.put("createdAt", invitedTs != null ? invitedTs.toString() : "");
                    m.put("invitedAt", invitedTs != null ? invitedTs.toString() : "");
                    m.put("updatedAt", s.getUpdatedAt() != null ? s.getUpdatedAt().toString() : "");
                    boolean attended = "CONFIRMED".equalsIgnoreCase(s.getStatus())
                            || "ACCEPTED".equalsIgnoreCase(s.getStatus())
                            || "COMPLETED".equalsIgnoreCase(s.getStatus())
                            || "ATTENDED".equalsIgnoreCase(s.getStatus());
                    m.put("attended", attended);
                    return m;
                })
                .toList();
    }

    @PostMapping("/audition-invitations/{id}/respond")
    public Map<String, Object> respondAudition(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount me = requireProfessional(request);
        List<Long> artistIds = findAllArtistIdsForUser(me);
        if (artistIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Artist profile not found.");
        }
        AuditionSchedule schedule = auditionRepo.findById(id)
                .filter(s -> artistIds.contains(s.getArtistId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audition invitation not found."));
        String rawStatus = body != null ? body.getOrDefault("status", "CONFIRMED") : "CONFIRMED";
        String action = rawStatus == null || rawStatus.isBlank() ? "CONFIRMED" : rawStatus.trim().toUpperCase(Locale.ROOT);
        if ("ACCEPT".equals(action) || "ACCEPTED".equals(action) || "CONFIRM".equals(action)) {
            action = "CONFIRMED";
        } else if ("DECLINE".equals(action)) {
            action = "DECLINED";
        } else if ("CANCEL".equals(action)) {
            action = "CANCELLED";
        } else if ("RESCHEDULE_REQUESTED".equals(action) || "RESCHEDULE".equals(action)) {
            action = "RESCHEDULED";
            if (body != null && body.get("requestedDate") != null && !body.get("requestedDate").isBlank()) {
                schedule.setRescheduleRequestedDate(LocalDate.parse(body.get("requestedDate").trim()));
            }
            if (body != null && body.get("requestedTime") != null) {
                schedule.setRescheduleRequestedTime(body.get("requestedTime").trim());
            }
            if (body != null && body.get("reason") != null) {
                schedule.setRescheduleReason(body.get("reason").trim());
            }
        }
        if (body != null && body.get("auditionVideoUrl") != null && !body.get("auditionVideoUrl").isBlank()) {
            schedule.setAuditionVideoUrl(body.get("auditionVideoUrl").trim());
        }
        schedule.setStatus(action);
        schedule.setUpdatedAt(LocalDateTime.now());
        AuditionSchedule saved = auditionRepo.save(schedule);

        Optional<ProjectApplication> linkedApp = saved.getApplicationId() != null
                ? applicationRepo.findById(saved.getApplicationId())
                : applicationRepo.findFirstByProjectIdAndArtistIdOrderByIdDesc(saved.getProjectId(), saved.getArtistId());
        final String finalAction = action;
        linkedApp.ifPresent(pa -> {
            String cur = pa.getStatus() == null ? "" : pa.getStatus().toUpperCase(Locale.ROOT);
            if ("RESCHEDULE_REQUESTED".equals(finalAction)
                    && Set.of("APPLIED", "SUBMITTED", "SHORTLISTED", "INVITED", "AUDITION_INVITED", "AUDITION_SCHEDULED", "RESCHEDULED").contains(cur)) {
                pa.setStatus("RESCHEDULE_REQUESTED");
                pa.setUpdatedAt(LocalDateTime.now());
                applicationRepo.save(pa);
            } else if ("CONFIRMED".equals(finalAction)
                    && Set.of("APPLIED", "SUBMITTED", "INVITED", "AUDITION_INVITED", "RESCHEDULE_REQUESTED", "RESCHEDULED").contains(cur)) {
                pa.setStatus("AUDITION_SCHEDULED");
                pa.setUpdatedAt(LocalDateTime.now());
                applicationRepo.save(pa);
            }
        });

        if (saved.getCompanyId() != null) {
            try {
                castingCompanyRepo.findById(saved.getCompanyId()).ifPresent(company ->
                        notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                                "Audition Response: " + me.getFullName(),
                                me.getFullName() + " marked audition as " + saved.getStatus() + " for "
                                        + (saved.getRoleName() != null ? saved.getRoleName() : "audition")
                                        + (saved.getRescheduleReason() != null && !saved.getRescheduleReason().isBlank()
                                            ? " (Reason: " + saved.getRescheduleReason() + ")" : "") + "."));
            } catch (Exception ignored) {
            }
        }
        return Map.of("id", saved.getId(), "status", saved.getStatus(),
                "auditionVideoUrl", saved.getAuditionVideoUrl() != null ? saved.getAuditionVideoUrl() : "");
    }

    @PostMapping(value = "/audition-invitations/{id}/self-tape", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> submitSelfTape(
            @PathVariable("id") Long id,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "videoUrl", required = false) String videoUrl,
            HttpServletRequest request
    ) {
        UserAccount me = requireProfessional(request);
        List<Long> artistIds = findAllArtistIdsForUser(me);
        if (artistIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Artist profile not found.");
        }
        AuditionSchedule schedule = auditionRepo.findById(id)
                .filter(s -> artistIds.contains(s.getArtistId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audition invitation not found."));
        String finalUrl = (file != null && !file.isEmpty()) ? fileStorage.store(file, "reels")
                : (videoUrl != null ? videoUrl.trim() : "");
        if (finalUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload a self-tape video or provide a video URL.");
        }
        schedule.setAuditionVideoUrl(finalUrl);
        schedule.setStatus("COMPLETED");
        schedule.setUpdatedAt(LocalDateTime.now());
        AuditionSchedule saved = auditionRepo.save(schedule);

        if (saved.getApplicationId() != null) {
            applicationRepo.findById(saved.getApplicationId()).ifPresent(pa -> {
                pa.setAuditionVideoUrl(finalUrl);
                if (Set.of("APPLIED", "SHORTLISTED", "INVITED", "AUDITION_INVITED", "RESCHEDULED")
                        .contains(String.valueOf(pa.getStatus()).toUpperCase(Locale.ROOT))) {
                    pa.setStatus("AUDITION_COMPLETED");
                }
                pa.setUpdatedAt(LocalDateTime.now());
                applicationRepo.save(pa);
            });
        }
        if (saved.getCompanyId() != null) {
            castingCompanyRepo.findById(saved.getCompanyId()).ifPresent(company ->
                    notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                            "Self-Tape Received: " + me.getFullName(),
                            me.getFullName() + " submitted a self-tape audition video for " + saved.getRoleName() + "."));
        }
        return Map.of("id", saved.getId(), "status", saved.getStatus(), "auditionVideoUrl", finalUrl);
    }

    // ==================== ACTOR ROLE OFFERS, ARTIST CONTRACTS & CONFIRMATION GATE ====================

    @GetMapping("/casting/offers")
    public List<Map<String, Object>> listMyRoleOffers(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        List<Long> artistIds = findAllArtistIdsForUser(me);
        if (artistIds.isEmpty()) return List.of();

        Map<Long, CastingProject> projMap = castingProjectRepo.findAll().stream()
                .collect(Collectors.toMap(CastingProject::getId, Function.identity()));
        Map<Long, CastingCompany> compMap = castingCompanyRepo.findAll().stream()
                .collect(Collectors.toMap(CastingCompany::getId, Function.identity()));
        Map<Long, ArtistContract> contractByOfferId = artistIds.stream()
                .flatMap(aid -> artistContractRepo.findByArtistIdOrderByIdDesc(aid).stream())
                .filter(c -> c.getOfferId() != null)
                .collect(Collectors.toMap(ArtistContract::getOfferId, c -> c, (a, b) -> a));

        List<ActorOffer> allOffers = artistIds.stream()
                .flatMap(aid -> actorOfferRepo.findByArtistIdOrderByIdDesc(aid).stream())
                .sorted(Comparator.comparing(ActorOffer::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        List<ProfessionalAvailability> availList = availabilityRepository.findByUserOrderByAvailableDateAsc(me);
        Map<LocalDate, ProfessionalAvailability> blockedByDate = availList.stream()
                .filter(a -> a.getAvailableDate() != null && !"AVAILABLE".equalsIgnoreCase(a.getStatus()))
                .collect(Collectors.toMap(ProfessionalAvailability::getAvailableDate, Function.identity(), (a, b) -> a));

        Map<Long, Set<LocalDate>> offerDatesById = new LinkedHashMap<>();
        for (ActorOffer ao : allOffers) {
            offerDatesById.put(ao.getId(), resolveOfferDates(ao, projMap.get(ao.getProjectId())));
        }

        return allOffers.stream().map(o -> {
            CastingProject p = projMap.get(o.getProjectId());
            CastingCompany c = compMap.get(o.getCompanyId());
            ArtistContract ct = contractByOfferId.get(o.getId());
            Set<LocalDate> myDates = offerDatesById.getOrDefault(o.getId(), Set.of());
            String stUpper = o.getStatus() != null ? o.getStatus().toUpperCase(Locale.ROOT) : "";
            boolean alreadyConfirmedSelf = Set.of("OFFER_ACCEPTED", "CONFIRMED", "CONTRACT_SIGNED").contains(stUpper);

            List<String> conflictDetails = new ArrayList<>();
            Set<String> conflictDateStrs = new java.util.TreeSet<>();
            if (!"OFFER_DECLINED".equals(stUpper) && !myDates.isEmpty()) {
                if (!alreadyConfirmedSelf) {
                    for (LocalDate d : myDates) {
                        ProfessionalAvailability blk = blockedByDate.get(d);
                        if (blk != null) {
                            conflictDateStrs.add(d.toString());
                            String note = blk.getNote() != null && !blk.getNote().isBlank() ? blk.getNote() : "Blocked on your calendar";
                            conflictDetails.add(d + " (" + note + ")");
                        }
                    }
                }
                for (ActorOffer other : allOffers) {
                    if (Objects.equals(other.getId(), o.getId())) continue;
                    String otherSt = other.getStatus() != null ? other.getStatus().toUpperCase(Locale.ROOT) : "";
                    if ("OFFER_DECLINED".equals(otherSt)) continue;
                    Set<LocalDate> otherDates = offerDatesById.getOrDefault(other.getId(), Set.of());
                    List<LocalDate> overlap = myDates.stream().filter(otherDates::contains).sorted().toList();
                    if (!overlap.isEmpty()) {
                        CastingProject op = projMap.get(other.getProjectId());
                        String opTitle = op != null ? op.getProjectTitle() : "Project #" + other.getProjectId();
                        overlap.forEach(d -> conflictDateStrs.add(d.toString()));
                        conflictDetails.add("Overlaps with '" + opTitle + "' (" + other.getRoleName() + ") on "
                                + overlap.stream().map(LocalDate::toString).collect(Collectors.joining(", ")));
                    }
                }
            }

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", o.getId());
            m.put("applicationId", o.getApplicationId());
            m.put("projectId", o.getProjectId());
            m.put("projectTitle", p != null ? p.getProjectTitle() : "Movie Project");
            m.put("companyId", o.getCompanyId());
            m.put("companyName", c != null ? c.getCompanyName() : "Casting Studio");
            m.put("roleName", o.getRoleName());
            m.put("roleDetails", o.getRoleDetails());
            m.put("remuneration", o.getRemuneration());
            m.put("remunerationBasis", o.getRemunerationBasis());
            m.put("shootingDates", o.getShootingDates());
            m.put("shootingStartDate", o.getShootingStartDate() != null ? o.getShootingStartDate().toString()
                    : (p != null && p.getShootingStartDate() != null ? p.getShootingStartDate().toString() : ""));
            m.put("shootingEndDate", o.getShootingEndDate() != null ? o.getShootingEndDate().toString()
                    : (p != null && p.getShootingEndDate() != null ? p.getShootingEndDate().toString() : ""));
            m.put("selectedShootingDates", o.getSelectedShootingDates() != null ? o.getSelectedShootingDates() : "");
            m.put("workingConditions", o.getWorkingConditions());
            m.put("offerMessage", o.getOfferMessage());
            m.put("status", o.getStatus());
            m.put("contractId", ct != null ? ct.getId() : null);
            m.put("contractStatus", ct != null ? ct.getContractStatus() : null);
            m.put("documentPath", ct != null ? ct.getDocumentPath() : null);
            m.put("hasDateConflict", !conflictDateStrs.isEmpty());
            m.put("conflictDates", new ArrayList<>(conflictDateStrs));
            m.put("conflictMessage", conflictDetails.isEmpty() ? "" : "Date conflict detected: " + String.join("; ", conflictDetails.stream().distinct().limit(4).toList()));
            m.put("createdAt", o.getCreatedAt() != null ? o.getCreatedAt().toString() : "");
            m.put("respondedAt", o.getRespondedAt() != null ? o.getRespondedAt().toString() : "");
            return m;
        }).toList();
    }

    private Set<LocalDate> resolveOfferDates(ActorOffer offer, CastingProject project) {
        Set<LocalDate> dates = new java.util.TreeSet<>();
        if (offer != null && offer.getSelectedShootingDates() != null && !offer.getSelectedShootingDates().isBlank()) {
            for (String token : offer.getSelectedShootingDates().split(",")) {
                String t = token.trim();
                if (!t.isBlank()) {
                    try { dates.add(LocalDate.parse(t)); } catch (Exception ignored) {}
                }
            }
        }
        if (!dates.isEmpty()) return dates;
        LocalDate start = offer != null ? offer.getShootingStartDate() : null;
        LocalDate end = offer != null ? offer.getShootingEndDate() : null;
        if (start == null && offer != null && offer.getShootingDates() != null && !offer.getShootingDates().isBlank()) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{4}-\\d{2}-\\d{2})").matcher(offer.getShootingDates());
            if (m.find()) start = LocalDate.parse(m.group(1));
            if (m.find()) end = LocalDate.parse(m.group(1));
        }
        if (start == null && project != null) {
            start = project.getShootingStartDate();
            end = project.getShootingEndDate();
        }
        if (start == null) return dates;
        if (end == null || end.isBefore(start)) end = start;
        LocalDate cursor = start;
        int guard = 0;
        while (!cursor.isAfter(end) && guard < 180) {
            dates.add(cursor);
            cursor = cursor.plusDays(1);
            guard++;
        }
        return dates;
    }

    @PostMapping("/casting/offers/{id}/respond")
    public Map<String, Object> respondToRoleOffer(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount me = requireProfessional(request);
        List<Long> artistIds = findAllArtistIdsForUser(me);
        if (artistIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Artist profile not found.");
        }
        ActorOffer offer = actorOfferRepo.findById(id)
                .filter(o -> artistIds.contains(o.getArtistId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Role offer not found."));

        String action = body.getOrDefault("action", "ACCEPT").trim().toUpperCase(Locale.ROOT);
        boolean accepted = "ACCEPT".equals(action) || "OFFER_ACCEPTED".equals(action);
        offer.setActorNote(body.getOrDefault("note", "").trim());
        offer.setRespondedAt(LocalDateTime.now());
        offer.setUpdatedAt(LocalDateTime.now());

        Optional<ArtistContract> contractOpt = artistContractRepo.findFirstByOfferIdOrderByIdDesc(offer.getId());
        boolean contractAlreadySigned = contractOpt.isPresent()
                && Set.of("SIGNED", "ACTIVE", "COMPLETED").contains(String.valueOf(contractOpt.get().getContractStatus()).toUpperCase(Locale.ROOT));

        String newStatus = accepted ? (contractAlreadySigned ? "CONFIRMED" : "OFFER_ACCEPTED") : "OFFER_DECLINED";
        offer.setStatus(newStatus);
        ActorOffer saved = actorOfferRepo.save(offer);

        applicationRepo.findById(saved.getApplicationId()).ifPresent(pa -> {
            pa.setStatus(newStatus);
            pa.setUpdatedAt(LocalDateTime.now());
            applicationRepo.save(pa);
        });

        List<String> blockedDates = List.of();
        ArtistContract linkedContract = contractOpt.orElse(null);
        if (accepted) {
            CastingProject proj = castingProjectRepo.findById(saved.getProjectId()).orElse(null);
            if (linkedContract == null) {
                ArtistContract c = new ArtistContract();
                c.setCompanyId(saved.getCompanyId());
                c.setProjectId(saved.getProjectId());
                c.setArtistId(saved.getArtistId());
                c.setApplicationId(saved.getApplicationId());
                c.setOfferId(saved.getId());
                c.setRoleName(saved.getRoleName());
                c.setContractTitle((proj != null ? proj.getProjectTitle() : "Movie Project") + " — " + saved.getRoleName() + " Agreement");
                c.setCompensationAmount(saved.getRemuneration());
                c.setPaymentTerms("50% advance, 50% on wrap");
                c.setWorkingConditions(saved.getWorkingConditions());
                c.setShootingDates(saved.getShootingDates());
                c.setContractStatus("SENT");
                c.setStartDate(saved.getShootingStartDate() != null ? saved.getShootingStartDate()
                        : (proj != null && proj.getShootingStartDate() != null ? proj.getShootingStartDate() : LocalDate.now()));
                c.setEndDate(saved.getShootingEndDate() != null ? saved.getShootingEndDate()
                        : (proj != null && proj.getShootingEndDate() != null ? proj.getShootingEndDate() : LocalDate.now().plusMonths(1)));
                c.setNotes(saved.getWorkingConditions());
                linkedContract = artistContractRepo.save(c);
            }
            blockedDates = blockShootingDatesForProfessional(me, saved, linkedContract, proj);
        }
        if (availabilitySyncService != null) {
            availabilitySyncService.syncForUser(me);
        }

        castingCompanyRepo.findById(saved.getCompanyId()).ifPresent(company ->
                notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                        "Role Offer " + newStatus + ": " + me.getFullName(),
                        me.getFullName() + " responded " + newStatus + " for role '" + saved.getRoleName() + "'."));

        return Map.of("id", saved.getId(), "status", saved.getStatus(), "blockedDates", blockedDates);
    }

    @GetMapping("/casting/artist-contracts")
    public List<Map<String, Object>> listMyArtistContracts(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        String email = me.getEmail() != null ? me.getEmail().trim() : "";
        List<ArtistProfile> matchingArtists = email.isEmpty()
                ? List.of()
                : artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(email);
        if (matchingArtists.isEmpty()) return List.of();
        List<Long> artistIds = matchingArtists.stream().map(ArtistProfile::getId).toList();
        Map<Long, CastingProject> projMap = castingProjectRepo.findAll().stream()
                .collect(Collectors.toMap(CastingProject::getId, Function.identity()));
        Map<Long, CastingCompany> compMap = castingCompanyRepo.findAll().stream()
                .collect(Collectors.toMap(CastingCompany::getId, Function.identity()));
        Map<Long, ActorOffer> offerMap = new LinkedHashMap<>();
        for (Long aid : artistIds) {
            actorOfferRepo.findByArtistIdOrderByIdDesc(aid)
                    .forEach(o -> offerMap.putIfAbsent(o.getId(), o));
        }

        return artistContractRepo.findByArtistIdInOrderByIdDesc(artistIds).stream()
                .filter(c -> c.getContractStatus() != null && !"DRAFT".equalsIgnoreCase(c.getContractStatus().trim()))
                .map(c -> {
            CastingProject p = projMap.get(c.getProjectId());
            CastingCompany co = compMap.get(c.getCompanyId());
            ActorOffer linkedOffer = c.getOfferId() != null ? offerMap.get(c.getOfferId()) : null;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("projectId", c.getProjectId());
            m.put("projectTitle", p != null ? p.getProjectTitle() : "Project #" + c.getProjectId());
            m.put("projectType", p != null && p.getProjectType() != null ? p.getProjectType() : "Movie");
            m.put("companyId", c.getCompanyId());
            m.put("companyName", co != null ? co.getCompanyName() : "Casting Studio");
            m.put("companyLogoPath", co != null && co.getCompanyLogoPath() != null ? co.getCompanyLogoPath() : "");
            m.put("applicationId", c.getApplicationId());
            m.put("offerId", c.getOfferId());
            m.put("roleName", c.getRoleName());
            m.put("contractTitle", c.getContractTitle());
            m.put("compensationAmount", c.getCompensationAmount());
            m.put("remunerationBasis", linkedOffer != null && linkedOffer.getRemunerationBasis() != null ? linkedOffer.getRemunerationBasis() : "Per Project");
            m.put("paymentTerms", c.getPaymentTerms());
            m.put("workingConditions", c.getWorkingConditions());
            m.put("shootingDates", c.getShootingDates());
            m.put("selectedShootingDates", c.getSelectedShootingDates() != null && !c.getSelectedShootingDates().isBlank()
                    ? c.getSelectedShootingDates()
                    : (linkedOffer != null && linkedOffer.getSelectedShootingDates() != null ? linkedOffer.getSelectedShootingDates() : ""));
            m.put("roleDetails", linkedOffer != null && linkedOffer.getRoleDetails() != null ? linkedOffer.getRoleDetails() : "");
            m.put("offerMessage", linkedOffer != null && linkedOffer.getOfferMessage() != null ? linkedOffer.getOfferMessage() : "");
            m.put("contractStatus", c.getContractStatus());
            m.put("startDate", c.getStartDate() != null ? c.getStartDate().toString() : "");
            m.put("endDate", c.getEndDate() != null ? c.getEndDate().toString() : "");
            m.put("documentPath", c.getDocumentPath());
            m.put("notes", c.getNotes());
            m.put("actorSignedAt", c.getActorSignedAt() != null ? c.getActorSignedAt().toString() : "");
            m.put("actorSignatureName", c.getActorSignatureName());
            m.put("actorSignatureData", c.getActorSignatureData());
            return m;
        }).toList();
    }

    @PostMapping("/casting/artist-contracts/{id}/sign")
    public Map<String, Object> signArtistContract(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount me = requireProfessional(request);
        String email = me.getEmail() != null ? me.getEmail().trim() : "";
        List<ArtistProfile> matchingArtists = email.isEmpty()
                ? List.of()
                : artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(email);
        if (matchingArtists.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Artist profile not found.");
        }
        Set<Long> artistIds = matchingArtists.stream().map(ArtistProfile::getId).collect(Collectors.toSet());
        ArtistContract contract = artistContractRepo.findById(id)
                .filter(c -> artistIds.contains(c.getArtistId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found."));
        if (contract.getContractStatus() == null || "DRAFT".equalsIgnoreCase(contract.getContractStatus().trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Contract has not been sent to the artist yet.");
        }

        String sigName = body != null && body.get("signatureName") != null && !body.get("signatureName").isBlank()
                ? body.get("signatureName").trim() : me.getFullName();
        String sigData = body != null && body.get("signatureDataUrl") != null && !body.get("signatureDataUrl").isBlank()
                ? body.get("signatureDataUrl").trim() : null;
        if (sigData != null && !sigData.startsWith("data:image/")) {
            sigData = null;
        }
        contract.setContractStatus("SIGNED");
        contract.setActorSignatureName(sigName);
        contract.setActorSignatureData(sigData);
        contract.setActorSignedAt(LocalDateTime.now());
        ArtistContract saved = artistContractRepo.save(contract);

        boolean confirmed = true;
        ActorOffer linkedOffer = null;
        if (saved.getOfferId() != null) {
            Optional<ActorOffer> offerOpt = actorOfferRepo.findById(saved.getOfferId());
            if (offerOpt.isPresent()) {
                ActorOffer offer = offerOpt.get();
                boolean offerAccepted = "OFFER_ACCEPTED".equalsIgnoreCase(offer.getStatus())
                        || "CONFIRMED".equalsIgnoreCase(offer.getStatus());
                offer.setStatus(offerAccepted ? "CONFIRMED" : "CONTRACT_SIGNED");
                offer.setUpdatedAt(LocalDateTime.now());
                linkedOffer = actorOfferRepo.save(offer);
                confirmed = offerAccepted;
            }
        }
        CastingProject proj = castingProjectRepo.findById(saved.getProjectId()).orElse(null);
        List<String> blockedDates = blockShootingDatesForProfessional(me, linkedOffer, saved, proj);
        if (availabilitySyncService != null) {
            availabilitySyncService.syncForUser(me);
        }
        final String appNextStatus = confirmed ? "CONFIRMED" : "CONTRACT_SIGNED";
        Long appId = saved.getApplicationId();
        if (appId != null) {
            applicationRepo.findById(appId).ifPresent(pa -> {
                pa.setStatus(appNextStatus);
                pa.setUpdatedAt(LocalDateTime.now());
                applicationRepo.save(pa);
            });
        } else {
            applicationRepo.findFirstByProjectIdAndArtistIdOrderByIdDesc(saved.getProjectId(), saved.getArtistId()).ifPresent(pa -> {
                pa.setStatus(appNextStatus);
                pa.setUpdatedAt(LocalDateTime.now());
                applicationRepo.save(pa);
            });
        }

        castingCompanyRepo.findById(saved.getCompanyId()).ifPresent(company ->
                notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                        "Contract Signed: " + me.getFullName(),
                        me.getFullName() + " signed agreement '" + saved.getContractTitle() + "'. Project status: " + appNextStatus + "."));

        return Map.of("id", saved.getId(), "contractStatus", saved.getContractStatus(),
                "applicationStatus", appNextStatus, "blockedDates", blockedDates);
    }

    private List<String> blockShootingDatesForProfessional(UserAccount me, ActorOffer offer, ArtistContract contract, CastingProject project) {
        String projTitle = project != null && project.getProjectTitle() != null ? project.getProjectTitle() : "Movie Shoot";
        String role = offer != null && offer.getRoleName() != null ? offer.getRoleName()
                : (contract != null && contract.getRoleName() != null ? contract.getRoleName() : "Cast");
        String note = ("Booked: " + projTitle + " (" + role + ")").trim();
        if (note.length() > 240) note = note.substring(0, 240);

        List<LocalDate> datesToBlock = new ArrayList<>();
        String rawSelected = offer != null && offer.getSelectedShootingDates() != null && !offer.getSelectedShootingDates().isBlank()
                ? offer.getSelectedShootingDates()
                : (contract != null ? contract.getSelectedShootingDates() : null);
        if (rawSelected != null && !rawSelected.isBlank()) {
            for (String token : rawSelected.split(",")) {
                String t = token.trim();
                if (!t.isBlank()) {
                    try { datesToBlock.add(LocalDate.parse(t)); } catch (Exception ignored) {}
                }
            }
        }
        if (datesToBlock.isEmpty()) {
            String rawTextDates = offer != null && offer.getShootingDates() != null && !offer.getShootingDates().isBlank()
                    ? offer.getShootingDates()
                    : (contract != null ? contract.getShootingDates() : null);
            LocalDate start = offer != null ? offer.getShootingStartDate() : null;
            LocalDate end = offer != null ? offer.getShootingEndDate() : null;
            if (start == null && rawTextDates != null && !rawTextDates.isBlank()) {
                List<LocalDate> parsedTokens = new ArrayList<>();
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{4}-\\d{2}-\\d{2})").matcher(rawTextDates);
                while (m.find()) {
                    try { parsedTokens.add(LocalDate.parse(m.group(1))); } catch (Exception ignored) {}
                }
                if (parsedTokens.size() >= 2 && !rawTextDates.toLowerCase(Locale.ROOT).contains(" to ")) {
                    datesToBlock.addAll(parsedTokens);
                } else if (!parsedTokens.isEmpty()) {
                    start = parsedTokens.get(0);
                    end = parsedTokens.size() > 1 ? parsedTokens.get(parsedTokens.size() - 1) : start;
                }
            }
            if (datesToBlock.isEmpty()) {
                if (start == null && contract != null) {
                    start = contract.getStartDate();
                    end = contract.getEndDate();
                }
                if (start == null && project != null) {
                    start = project.getShootingStartDate();
                    end = project.getShootingEndDate();
                }
                if (start == null) return List.of();
                if (end == null || end.isBefore(start)) end = start;
                LocalDate cursor = start;
                int guard = 0;
                while (!cursor.isAfter(end) && guard < 180) {
                    datesToBlock.add(cursor);
                    cursor = cursor.plusDays(1);
                    guard++;
                }
            }
        }

        List<String> blocked = new ArrayList<>();
        for (LocalDate d : datesToBlock.stream().distinct().sorted().limit(180).toList()) {
            ProfessionalAvailability item = availabilityRepository.findByUserAndAvailableDate(me, d)
                    .orElseGet(ProfessionalAvailability::new);
            item.setUser(me);
            item.setAvailableDate(d);
            item.setStatus("BLOCKED");
            item.setNote(note);
            availabilityRepository.save(item);
            blocked.add(d.toString());
        }
        if (!blocked.isEmpty()) {
            syncAvailabilityLabelFromCalendar(me);
        }
        if (availabilitySyncService != null) {
            availabilitySyncService.syncForUser(me);
        }
        return blocked;
    }

    // ==================== ACTOR <-> CASTING STUDIO MESSAGES & SHOOT SCHEDULES ====================

    @GetMapping("/casting/studio-messages")
    public List<Map<String, Object>> listStudioMessages(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        List<Long> artistIds = findAllArtistIdsForUser(me);
        if (artistIds.isEmpty()) return List.of();
        Map<Long, CastingCompany> compMap = castingCompanyRepo.findAll().stream()
                .collect(Collectors.toMap(CastingCompany::getId, Function.identity()));
        Map<Long, CastingProject> projMap = castingProjectRepo.findAll().stream()
                .collect(Collectors.toMap(CastingProject::getId, Function.identity()));

        return artistIds.stream()
                .flatMap(aid -> communicationMessageRepo.findByArtistIdOrderBySentAtDesc(aid).stream())
                .sorted(Comparator.comparing(CommunicationMessage::getSentAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(m -> {
            CastingCompany co = compMap.get(m.getCompanyId());
            CastingProject p = m.getProjectId() != null ? projMap.get(m.getProjectId()) : null;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", m.getId());
            row.put("companyId", m.getCompanyId());
            row.put("companyName", co != null ? co.getCompanyName() : "Casting Studio");
            row.put("projectId", m.getProjectId());
            row.put("projectTitle", p != null ? p.getProjectTitle() : "Casting Conversation");
            row.put("channel", m.getChannel());
            row.put("subject", m.getSubject());
            row.put("messageBody", m.getMessageBody());
            row.put("senderName", m.getSenderName());
            row.put("senderRole", m.getSenderRole() != null ? m.getSenderRole() : "CASTING");
            row.put("attachmentUrl", m.getAttachmentUrl());
            row.put("attachmentName", m.getAttachmentName());
            row.put("sentAt", m.getSentAt() != null ? m.getSentAt().toString() : "");
            return row;
        }).toList();
    }

    @PostMapping("/casting/studio-messages")
    public ResponseEntity<Map<String, Object>> replyToStudioMessage(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        ArtistProfile artist = artistRepo.findByEmailIgnoreCase(me.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Artist profile not found."));
        Long companyId = body.get("companyId") != null ? Long.valueOf(String.valueOf(body.get("companyId"))) : null;
        if (companyId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "companyId is required.");
        CastingCompany company = castingCompanyRepo.findById(companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting Company not found."));

        Long projectId = body.get("projectId") != null && !String.valueOf(body.get("projectId")).isBlank()
                ? Long.valueOf(String.valueOf(body.get("projectId"))) : null;
        String subject = body.get("subject") != null && !String.valueOf(body.get("subject")).isBlank()
                ? String.valueOf(body.get("subject")).trim() : "Actor Reply";
        String text = body.get("messageBody") != null ? String.valueOf(body.get("messageBody")).trim() : "";
        if (text.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "messageBody is required.");

        CommunicationMessage msg = new CommunicationMessage();
        msg.setCompanyId(company.getId());
        msg.setArtistId(artist.getId());
        msg.setProjectId(projectId);
        msg.setChannel("PORTAL_MESSAGE");
        msg.setSubject(subject);
        msg.setMessageBody(text);
        msg.setSenderName(me.getFullName());
        msg.setSenderRole("ACTOR");
        if (body.get("attachmentUrl") != null) msg.setAttachmentUrl(String.valueOf(body.get("attachmentUrl")));
        if (body.get("attachmentName") != null) msg.setAttachmentName(String.valueOf(body.get("attachmentName")));
        msg.setSentAt(LocalDateTime.now());
        CommunicationMessage saved = communicationMessageRepo.save(msg);

        notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                "Message from " + me.getFullName(),
                subject + ": " + text);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "id", saved.getId(),
                "companyId", saved.getCompanyId(),
                "senderRole", "ACTOR",
                "messageBody", saved.getMessageBody()
        ));
    }

    @GetMapping("/casting/shoot-schedules")
    public List<Map<String, Object>> listMyShootSchedules(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        Set<Long> myArtistIds = new HashSet<>(findAllArtistIdsForUser(me));
        if (myArtistIds.isEmpty()) return List.of();
        Map<Long, CastingCompany> compMap = castingCompanyRepo.findAll().stream()
                .collect(Collectors.toMap(CastingCompany::getId, Function.identity()));

        return shootScheduleRepo.findAll().stream()
                .filter(s -> s.getAssignedArtists() != null && s.getAssignedArtists().stream().anyMatch(a -> myArtistIds.contains(a.getId())))
                .sorted(Comparator.comparing(ProductionScheduleItem::getScheduleDate))
                .map(s -> {
                    CastingCompany co = compMap.get(s.getCompanyId());
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", s.getId());
                    m.put("projectId", s.getProject() != null ? s.getProject().getId() : null);
                    m.put("projectTitle", s.getProject() != null ? s.getProject().getProjectTitle() : "Production");
                    m.put("companyName", co != null ? co.getCompanyName() : "Casting Studio");
                    m.put("scheduleDate", s.getScheduleDate() != null ? s.getScheduleDate().toString() : "");
                    m.put("callTime", s.getCallTime());
                    m.put("wrapTime", s.getWrapTime());
                    m.put("locationName", s.getLocationName());
                    m.put("locationAddress", s.getLocationAddress());
                    m.put("sceneTitle", s.getSceneTitle());
                    m.put("sceneNotes", s.getSceneNotes());
                    m.put("status", s.getStatus());
                    return m;
                }).toList();
    }

    @GetMapping("/casting/payments")
    public List<Map<String, Object>> listMyCastingPayments(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        String email = me.getEmail() != null ? me.getEmail().trim() : "";
        if (email.isEmpty()) return List.of();
        List<Long> artistIds = artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(email).stream()
                .map(ArtistProfile::getId)
                .toList();
        if (artistIds.isEmpty()) return List.of();

        Map<Long, CastingCompany> compMap = castingCompanyRepo.findAll().stream()
                .collect(Collectors.toMap(CastingCompany::getId, Function.identity()));
        Map<Long, CastingProject> projMap = castingProjectRepo.findAll().stream()
                .collect(Collectors.toMap(CastingProject::getId, Function.identity()));

        return productionExpenseRepo.findByArtistIdInOrderByExpenseDateDescIdDesc(artistIds).stream().map(e -> {
            CastingCompany co = e.getCompanyId() != null ? compMap.get(e.getCompanyId()) : null;
            CastingProject pr = e.getProjectId() != null ? projMap.get(e.getProjectId()) : null;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("companyId", e.getCompanyId());
            m.put("companyName", co != null ? co.getCompanyName() : "Casting Studio");
            m.put("projectId", e.getProjectId());
            m.put("projectTitle", pr != null ? pr.getProjectTitle() : "Studio Production");
            m.put("category", e.getCategory());
            m.put("title", e.getTitle());
            m.put("amountInr", e.getAmountInr());
            m.put("paymentStatus", e.getPaymentStatus());
            m.put("paymentMethod", e.getPaymentMethod());
            java.time.LocalDateTime expDt = e.getCreatedAt() != null
                    ? (e.getExpenseDate() != null ? java.time.LocalDateTime.of(e.getExpenseDate(), e.getCreatedAt().toLocalTime()) : e.getCreatedAt())
                    : (e.getExpenseDate() != null ? e.getExpenseDate().atStartOfDay() : null);
            m.put("expenseDate", e.getExpenseDate() != null ? e.getExpenseDate().toString() : "");
            m.put("paymentDateTime", expDt != null ? expDt.toString() : "");
            m.put("notes", e.getNotes());
            return m;
        }).toList();
    }

    @GetMapping("/payments")
    public Map<String, Object> listAllMyPayments(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        List<Map<String, Object>> items = new ArrayList<>();

        Map<String, String> castingLogoByEmail = new HashMap<>();
        for (CastingCompany cc : castingCompanyRepo.findAll()) {
            if (cc.getCompanyEmail() != null && !cc.getCompanyEmail().isBlank() && cc.getCompanyLogoPath() != null && !cc.getCompanyLogoPath().isBlank()) {
                castingLogoByEmail.putIfAbsent(cc.getCompanyEmail().trim().toLowerCase(Locale.ROOT), cc.getCompanyLogoPath().trim());
            }
        }
        Map<String, String> brandLogoByEmail = new HashMap<>();
        for (BrandProfile bp : brandProfileRepo.findAll()) {
            if (bp.getAccountEmail() != null && !bp.getAccountEmail().isBlank() && bp.getLogoUrl() != null && !bp.getLogoUrl().isBlank()) {
                brandLogoByEmail.putIfAbsent(bp.getAccountEmail().trim().toLowerCase(Locale.ROOT), bp.getLogoUrl().trim());
            }
        }

        Set<Long> trackedEventBookingIds = new HashSet<>();
        List<PlatformPaymentRecord> platformRecords = platformPaymentRecordRepo.findByParticipantId(me.getId()).stream()
                .filter(p -> p.getReceiver() != null && Objects.equals(p.getReceiver().getId(), me.getId()))
                .toList();

        Map<String, BigDecimal> paidSumByGroup = new HashMap<>();
        Map<String, BigDecimal> paidSumByRefKey = new HashMap<>();
        java.util.regex.Pattern refPattern = java.util.regex.Pattern.compile("\\b(EW-CON-\\d+|PBK-[A-Z0-9]+)\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
        for (PlatformPaymentRecord p : platformRecords) {
            String gMod = p.getRelatedModule() == null ? "" : p.getRelatedModule().trim().toUpperCase(Locale.ROOT);
            Long gRec = p.getRelatedRecordId();
            Long gPayer = p.getPayer() != null ? p.getPayer().getId() : null;
            BigDecimal gPaid = nonNullAmt(p.getPaidAmount());
            if (gRec != null && gPayer != null && gPaid.compareTo(BigDecimal.ZERO) > 0) {
                String gKey = gMod + "|" + gRec + "|" + gPayer;
                paidSumByGroup.merge(gKey, gPaid, BigDecimal::add);
            }
            if (gPayer != null && gPaid.compareTo(BigDecimal.ZERO) > 0 && p.getDescription() != null) {
                java.util.regex.Matcher rm = refPattern.matcher(p.getDescription());
                if (rm.find()) {
                    paidSumByRefKey.merge(rm.group(1).toUpperCase(Locale.ROOT) + "|" + gPayer, gPaid, BigDecimal::add);
                }
            }
        }
        Set<String> seenPendingPlaceholders = new HashSet<>();

        for (PlatformPaymentRecord p : platformRecords) {
            String mod = p.getRelatedModule() == null ? "" : p.getRelatedModule().trim().toUpperCase(Locale.ROOT);
            String source;
            String sourceLabel;
            if (mod.startsWith("EVENT")) {
                source = "EVENTS";
                sourceLabel = "Events";
                if (p.getRelatedRecordId() != null) trackedEventBookingIds.add(p.getRelatedRecordId());
            } else if (mod.startsWith("BRAND")) {
                source = "BRANDS";
                sourceLabel = "Brands";
            } else {
                source = "MOVIES";
                sourceLabel = "Movies";
            }

            BigDecimal total = nonNullAmt(p.getTotalAmount());
            BigDecimal adv = nonNullAmt(p.getAdvanceAmount());
            BigDecimal paid = nonNullAmt(p.getPaidAmount());
            BigDecimal pending = p.getPendingAmount() != null ? p.getPendingAmount() : total.subtract(paid).max(BigDecimal.ZERO);
            String status = p.getPaymentStatus() == null ? "PENDING" : p.getPaymentStatus().trim().toUpperCase(Locale.ROOT);

            // Prevent double-counting / stale PENDING placeholders when payments already exist for the same item
            if ("PENDING".equals(status) && paid.compareTo(BigDecimal.ZERO) == 0) {
                BigDecimal otherPaid = BigDecimal.ZERO;
                if (p.getRelatedRecordId() != null && p.getPayer() != null) {
                    String gKey = mod + "|" + p.getRelatedRecordId() + "|" + p.getPayer().getId();
                    otherPaid = otherPaid.max(paidSumByGroup.getOrDefault(gKey, BigDecimal.ZERO));
                }
                String extractedRef = null;
                if (p.getPayer() != null && p.getDescription() != null) {
                    java.util.regex.Matcher rm = refPattern.matcher(p.getDescription());
                    if (rm.find()) {
                        extractedRef = rm.group(1).toUpperCase(Locale.ROOT);
                        otherPaid = otherPaid.max(paidSumByRefKey.getOrDefault(extractedRef + "|" + p.getPayer().getId(), BigDecimal.ZERO));
                    }
                }
                if (otherPaid.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal remBalance = total.subtract(otherPaid).max(BigDecimal.ZERO);
                    if (remBalance.compareTo(BigDecimal.ZERO) == 0) {
                        continue;
                    }
                    paid = otherPaid;
                    pending = remBalance;
                    status = "PARTIALLY_PAID";
                } else {
                    String dedupKey = source + "|" + (p.getPayer() != null ? p.getPayer().getId() : 0L) + "|"
                            + (extractedRef != null ? extractedRef : (p.getDescription() != null ? p.getDescription().trim().toLowerCase(Locale.ROOT) : ""))
                            + "|" + total.stripTrailingZeros().toPlainString();
                    if (!seenPendingPlaceholders.add(dedupKey)) {
                        continue;
                    }
                }
            }
            BigDecimal advPaid = BigDecimal.ZERO;
            String descLower = (p.getDescription() != null ? p.getDescription() : "").toLowerCase(Locale.ROOT);
            boolean looksLikeAdvance = "ADVANCE_PAID".equals(status)
                    || descLower.contains("advance")
                    || descLower.contains("token")
                    || descLower.contains("signing")
                    || (adv.compareTo(BigDecimal.ZERO) > 0 && paid.compareTo(BigDecimal.ZERO) > 0 && paid.compareTo(adv) <= 0);
            if ("PARTIALLY_PAID".equals(status) && looksLikeAdvance) {
                status = "ADVANCE_PAID";
            }
            if (paid.compareTo(BigDecimal.ZERO) > 0) {
                if (adv.compareTo(BigDecimal.ZERO) > 0) {
                    advPaid = paid.min(adv);
                } else if (looksLikeAdvance) {
                    advPaid = paid;
                }
            }
            String paymentType = switch (status) {
                case "PAID" -> "Full Payment Paid";
                case "ADVANCE_PAID" -> "Advance Paid";
                case "PARTIALLY_PAID" -> (looksLikeAdvance ? "Advance Paid" : "Partial / Milestone Paid");
                case "NOT_DUE" -> "Not Due Yet";
                default -> (looksLikeAdvance ? "Advance Pending" : "Pending Payment");
            };

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", "PLT-" + p.getId());
            row.put("source", source);
            row.put("sourceLabel", sourceLabel);
            row.put("relatedModule", mod);
            row.put("reference", p.getTransactionReference());
            row.put("payerName", p.getPayer() != null ? p.getPayer().getFullName() : sourceLabel + " Client");
            row.put("companyLogoPath", resolvePaymentPayerLogo(p.getPayer(), source, castingLogoByEmail, brandLogoByEmail));
            row.put("title", p.getDescription() != null && !p.getDescription().isBlank() ? p.getDescription() : (sourceLabel + " Payment"));
            row.put("paymentType", paymentType);
            row.put("totalAmount", total);
            row.put("advanceAmount", adv);
            row.put("advancePaidAmount", advPaid);
            row.put("paidAmount", paid);
            row.put("pendingAmount", pending);
            row.put("paymentStatus", status);
            String rawMethod = p.getPaymentMethod() != null ? p.getPaymentMethod().trim() : "";
            String displayMethod = ("PENDING".equals(status) || "NOT_DUE".equals(status)) && paid.compareTo(BigDecimal.ZERO) == 0
                    ? "—"
                    : ("MANUAL_RECORD".equalsIgnoreCase(rawMethod) ? "Manual Record" : (rawMethod.isEmpty() ? "—" : rawMethod));
            row.put("paymentMethod", displayMethod);
            java.time.LocalDateTime tsSource = p.getUpdatedAt() != null ? p.getUpdatedAt() : p.getCreatedAt();
            java.time.LocalDateTime dt = null;
            if (p.getPaymentDate() != null && tsSource != null) {
                dt = java.time.LocalDateTime.of(p.getPaymentDate(), tsSource.toLocalTime());
            } else if (tsSource != null) {
                dt = tsSource;
            } else if (p.getPaymentDate() != null) {
                dt = p.getPaymentDate().atStartOfDay();
            }
            row.put("paymentDate", p.getPaymentDate() != null ? p.getPaymentDate().toString() : (dt != null ? dt.toLocalDate().toString() : ""));
            row.put("paymentDateTime", dt != null ? dt.toString() : "");
            row.put("notes", p.getDescription() != null ? p.getDescription() : "");
            items.add(row);
        }

        // Include confirmed/completed Event bookings that do not yet have a PlatformPaymentRecord (or sync with EventPaymentRecord)
        List<EventProfessionalBooking> myEventBookings = eventBookingRepository.findByProfessionalOrderByIdDesc(me);
        Map<Long, EventProfessionalBooking> myEventBookingById = myEventBookings.stream()
                .collect(Collectors.toMap(EventProfessionalBooking::getId, Function.identity(), (a, b) -> a));

        if (eventPaymentRecordRepo != null) {
            for (Map<String, Object> row : items) {
                if (!"EVENTS".equals(row.get("source"))) continue;
                String st = String.valueOf(row.get("paymentStatus"));
                if ("PAID".equalsIgnoreCase(st)) continue;
                Object ridObj = row.get("id");
                // Find matching booking via PlatformPaymentRecord list if available
                platformRecords.stream()
                        .filter(p -> ("PLT-" + p.getId()).equals(ridObj) && p.getRelatedRecordId() != null)
                        .findFirst()
                        .map(p -> myEventBookingById.get(p.getRelatedRecordId()))
                        .filter(bk -> bk.getBookingCode() != null)
                        .flatMap(bk -> eventPaymentRecordRepo.findFirstByBookingReferenceIgnoreCaseOrderByIdDesc(bk.getBookingCode()))
                        .ifPresent(ep -> {
                            BigDecimal epPaid = nonNullAmt(ep.getPaidAmount());
                            BigDecimal curPaid = row.get("paidAmount") instanceof BigDecimal bd ? bd : BigDecimal.ZERO;
                            String epSt = ep.getPaymentStatus() == null ? "PENDING" : ep.getPaymentStatus().trim().toUpperCase(Locale.ROOT);
                            if ("PAID".equals(epSt) || epPaid.compareTo(curPaid) > 0) {
                                BigDecimal epTotal = ep.getBookingAmount() != null && ep.getBookingAmount().compareTo(BigDecimal.ZERO) > 0
                                        ? ep.getBookingAmount()
                                        : (row.get("totalAmount") instanceof BigDecimal td ? td : epPaid);
                                BigDecimal epRem = ep.getRemainingBalance() != null
                                        ? ep.getRemainingBalance()
                                        : epTotal.subtract(epPaid).max(BigDecimal.ZERO);
                                BigDecimal epAdv = nonNullAmt(ep.getAdvanceAmount());
                                boolean epLooksAdv = "ADVANCE_PAID".equals(epSt)
                                        || (ep.getNotes() != null && ep.getNotes().toLowerCase(Locale.ROOT).contains("advance"))
                                        || (epAdv.compareTo(BigDecimal.ZERO) > 0 && epPaid.compareTo(BigDecimal.ZERO) > 0 && epPaid.compareTo(epAdv) <= 0);
                                if ("PARTIALLY_PAID".equals(epSt) && epLooksAdv) {
                                    epSt = "ADVANCE_PAID";
                                }
                                BigDecimal epAdvPaid = epLooksAdv && epAdv.compareTo(BigDecimal.ZERO) == 0 ? epPaid : epPaid.min(epAdv);
                                row.put("totalAmount", epTotal);
                                row.put("advanceAmount", epAdv);
                                row.put("advancePaidAmount", epAdvPaid);
                                row.put("paidAmount", epPaid);
                                row.put("pendingAmount", epRem);
                                row.put("paymentStatus", epSt);
                                row.put("paymentType", "PAID".equals(epSt) ? "Full Payment Paid" : ("ADVANCE_PAID".equals(epSt) ? "Advance Paid" : ("PARTIALLY_PAID".equals(epSt) ? "Partial / Milestone Paid" : "Pending Payment")));
                                if (ep.getPaymentMode() != null && !ep.getPaymentMode().isBlank()) {
                                    row.put("paymentMethod", "MANUAL_RECORD".equalsIgnoreCase(ep.getPaymentMode()) ? "Manual Record" : ep.getPaymentMode());
                                }
                                if (ep.getNotes() != null && !ep.getNotes().isBlank()) {
                                    row.put("notes", ep.getNotes());
                                }
                                java.time.LocalDateTime epDt = ep.getUpdatedAt() != null ? ep.getUpdatedAt() : ep.getCreatedAt();
                                if (epDt != null) {
                                    row.put("paymentDate", epDt.toLocalDate().toString());
                                    row.put("paymentDateTime", epDt.toString());
                                }
                            }
                        });
            }
        }

        for (EventProfessionalBooking b : myEventBookings) {
            String st = b.getStatus() == null ? "" : b.getStatus().trim().toUpperCase(Locale.ROOT);
            EventPaymentRecord ep = (eventPaymentRecordRepo != null && b.getBookingCode() != null)
                    ? eventPaymentRecordRepo.findFirstByBookingReferenceIgnoreCaseOrderByIdDesc(b.getBookingCode()).orElse(null)
                    : null;
            if (!"CONFIRMED".equals(st) && !"COMPLETED".equals(st) && ep == null) continue;
            if (trackedEventBookingIds.contains(b.getId())) continue;
            BigDecimal fee = ep != null && ep.getBookingAmount() != null && ep.getBookingAmount().compareTo(BigDecimal.ZERO) > 0
                    ? ep.getBookingAmount()
                    : (b.getCounterOfferFee() != null ? b.getCounterOfferFee() : nonNullAmt(b.getOfferedFee()));
            if (fee.compareTo(BigDecimal.ZERO) <= 0) continue;
            BigDecimal paidAmt = ep != null ? nonNullAmt(ep.getPaidAmount()) : BigDecimal.ZERO;
            BigDecimal advAmt = ep != null ? nonNullAmt(ep.getAdvanceAmount()) : BigDecimal.ZERO;
            BigDecimal pendAmt = ep != null && ep.getRemainingBalance() != null ? ep.getRemainingBalance() : fee.subtract(paidAmt).max(BigDecimal.ZERO);
            String paySt = ep != null && ep.getPaymentStatus() != null ? ep.getPaymentStatus().trim().toUpperCase(Locale.ROOT) : "PENDING";
            String payType = switch (paySt) {
                case "PAID" -> "Full Payment Paid";
                case "ADVANCE_PAID" -> "Advance Paid";
                case "PARTIALLY_PAID" -> "Partial / Advance Paid";
                default -> "Awaiting Organizer Payment";
            };
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", "EVT-BK-" + b.getId());
            row.put("source", "EVENTS");
            row.put("sourceLabel", "Events");
            row.put("relatedModule", "EVENT_BOOKING");
            row.put("reference", b.getBookingCode() != null ? b.getBookingCode() : ("EVT-" + b.getId()));
            row.put("payerName", b.getOrganizer() != null ? b.getOrganizer().getFullName() : "Event Organizer");
            row.put("companyLogoPath", resolvePaymentPayerLogo(b.getOrganizer(), "EVENTS", castingLogoByEmail, brandLogoByEmail));
            row.put("title", b.getEvent() != null ? b.getEvent().getEventName() : "Event Assignment");
            row.put("paymentType", payType);
            row.put("totalAmount", fee);
            row.put("advanceAmount", advAmt);
            row.put("advancePaidAmount", "ADVANCE_PAID".equals(paySt) && advAmt.compareTo(BigDecimal.ZERO) == 0 ? paidAmt : paidAmt.min(advAmt));
            row.put("paidAmount", paidAmt);
            row.put("pendingAmount", pendAmt);
            row.put("paymentStatus", paySt);
            row.put("paymentMethod", ep != null && ep.getPaymentMode() != null ? ep.getPaymentMode() : "PENDING");
            java.time.LocalDateTime dt = ep != null && ep.getUpdatedAt() != null ? ep.getUpdatedAt() : (b.getUpdatedAt() != null ? b.getUpdatedAt() : b.getCreatedAt());
            row.put("paymentDate", dt != null ? dt.toLocalDate().toString() : "");
            row.put("paymentDateTime", dt != null ? dt.toString() : "");
            row.put("notes", ep != null && ep.getNotes() != null ? ep.getNotes() : ("Confirmed event booking (" + st + ")"));
            items.add(row);
        }

        if (eventPaymentRecordRepo != null) {
            Set<String> seenEventRefs = new HashSet<>();
            for (EventProfessionalBooking b : myEventBookings) {
                if (b.getBookingCode() != null) {
                    seenEventRefs.add(b.getBookingCode().trim().toUpperCase(Locale.ROOT));
                }
            }
            for (Map<String, Object> row : items) {
                if (!"EVENTS".equals(row.get("source"))) continue;
                Object refObj = row.get("reference");
                if (refObj != null) seenEventRefs.add(String.valueOf(refObj).trim().toUpperCase(Locale.ROOT));
            }
            String myFull = me.getFullName() != null ? me.getFullName().trim() : "";
            for (EventPaymentRecord ep : eventPaymentRecordRepo.findByPayeeTypeIgnoreCaseOrderByIdDesc("PROFESSIONAL")) {
                String epRef = ep.getBookingReference() != null ? ep.getBookingReference().trim().toUpperCase(Locale.ROOT) : "";
                if (!epRef.isEmpty() && seenEventRefs.contains(epRef)) continue;
                String payee = ep.getPayeeName() != null ? ep.getPayeeName().trim() : "";
                boolean nameMatch = !myFull.isEmpty() && payee.equalsIgnoreCase(myFull);
                if (!nameMatch) continue;
                BigDecimal fee = nonNullAmt(ep.getBookingAmount());
                BigDecimal paidAmt = nonNullAmt(ep.getPaidAmount());
                if (fee.compareTo(BigDecimal.ZERO) <= 0 && paidAmt.compareTo(BigDecimal.ZERO) <= 0) continue;
                BigDecimal advAmt = nonNullAmt(ep.getAdvanceAmount());
                BigDecimal pendAmt = ep.getRemainingBalance() != null ? ep.getRemainingBalance() : fee.subtract(paidAmt).max(BigDecimal.ZERO);
                String paySt = ep.getPaymentStatus() != null ? ep.getPaymentStatus().trim().toUpperCase(Locale.ROOT) : "PENDING";
                String payType = switch (paySt) {
                    case "PAID" -> "Full Payment Paid";
                    case "ADVANCE_PAID" -> "Advance Paid";
                    case "PARTIALLY_PAID" -> "Partial / Advance Paid";
                    default -> "Awaiting Organizer Payment";
                };
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", "EVT-PAY-" + ep.getId());
                row.put("source", "EVENTS");
                row.put("sourceLabel", "Events");
                row.put("relatedModule", "EVENT_PAYMENT");
                row.put("reference", !epRef.isEmpty() ? ep.getBookingReference() : ("EVT-PAY-" + ep.getId()));
                row.put("payerName", ep.getOrganizer() != null ? ep.getOrganizer().getFullName() : "Event Organizer");
                row.put("companyLogoPath", resolvePaymentPayerLogo(ep.getOrganizer(), "EVENTS", castingLogoByEmail, brandLogoByEmail));
                row.put("title", ep.getEvent() != null ? ep.getEvent().getEventName() : "Event Assignment");
                row.put("paymentType", payType);
                row.put("totalAmount", fee);
                row.put("advanceAmount", advAmt);
                row.put("advancePaidAmount", "ADVANCE_PAID".equals(paySt) && advAmt.compareTo(BigDecimal.ZERO) == 0 ? paidAmt : paidAmt.min(advAmt));
                row.put("paidAmount", paidAmt);
                row.put("pendingAmount", pendAmt);
                row.put("paymentStatus", paySt);
                String rawMode = ep.getPaymentMode() != null ? ep.getPaymentMode().trim() : "";
                row.put("paymentMethod", "MANUAL_RECORD".equalsIgnoreCase(rawMode) ? "Manual Record" : (rawMode.isEmpty() ? "PENDING" : rawMode));
                java.time.LocalDateTime dt = ep.getUpdatedAt() != null ? ep.getUpdatedAt() : ep.getCreatedAt();
                row.put("paymentDate", dt != null ? dt.toLocalDate().toString() : "");
                row.put("paymentDateTime", dt != null ? dt.toString() : "");
                row.put("notes", ep.getNotes() != null && !ep.getNotes().isBlank() ? ep.getNotes() : "Event professional payment");
                items.add(row);
                if (!epRef.isEmpty()) seenEventRefs.add(epRef);
            }
        }

        // Include Movies / Casting ProductionExpense records
        String email = me.getEmail() != null ? me.getEmail().trim() : "";
        List<Long> artistIds = email.isEmpty()
                ? List.of()
                : artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(email).stream().map(ArtistProfile::getId).toList();
        if (!artistIds.isEmpty()) {
            Map<Long, CastingCompany> compMap = castingCompanyRepo.findAll().stream()
                    .collect(Collectors.toMap(CastingCompany::getId, Function.identity()));
            Map<Long, CastingProject> projMap = castingProjectRepo.findAll().stream()
                    .collect(Collectors.toMap(CastingProject::getId, Function.identity()));
            List<ProductionExpense> myExpenses = productionExpenseRepo.findByArtistIdInOrderByExpenseDateDescIdDesc(artistIds);
            Map<String, BigDecimal> paidByMovieArtist = new HashMap<>();
            for (ProductionExpense e : myExpenses) {
                String stKey = e.getPaymentStatus() == null ? "" : e.getPaymentStatus().trim().toUpperCase(Locale.ROOT);
                if (Set.of("PAID", "REIMBURSED", "ADVANCE_PAID", "PARTIALLY_PAID").contains(stKey)) {
                    String maKey = (e.getCompanyId() != null ? e.getCompanyId() : 0L) + "|"
                            + (e.getProjectId() != null ? e.getProjectId() : 0L) + "|"
                            + (e.getArtistId() != null ? e.getArtistId() : 0L);
                    paidByMovieArtist.merge(maKey, nonNullAmt(e.getAmountInr()), BigDecimal::add);
                }
            }
            for (ProductionExpense e : myExpenses) {
                CastingCompany co = e.getCompanyId() != null ? compMap.get(e.getCompanyId()) : null;
                CastingProject pr = e.getProjectId() != null ? projMap.get(e.getProjectId()) : null;
                BigDecimal amt = nonNullAmt(e.getAmountInr());
                String status = e.getPaymentStatus() == null ? "PENDING" : e.getPaymentStatus().trim().toUpperCase(Locale.ROOT);
                if (amt.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                boolean isFullPaid = "PAID".equals(status) || "REIMBURSED".equals(status);
                boolean isAdvPaidStatus = "ADVANCE_PAID".equals(status);
                boolean isPartPaidStatus = "PARTIALLY_PAID".equals(status);
                boolean isSettledEntry = isFullPaid || isAdvPaidStatus || isPartPaidStatus;
                String combinedText = ((e.getTitle() == null ? "" : e.getTitle()) + " " + (e.getNotes() == null ? "" : e.getNotes())).toLowerCase(Locale.ROOT);
                boolean isAdvance = isAdvPaidStatus || combinedText.contains("advance") || combinedText.contains("token") || combinedText.contains("signing");

                BigDecimal adv = isAdvance ? amt : BigDecimal.ZERO;
                BigDecimal advPaid = (isAdvance && isSettledEntry) ? amt : BigDecimal.ZERO;
                BigDecimal paid = isSettledEntry ? amt : BigDecimal.ZERO;
                BigDecimal pending = isSettledEntry ? BigDecimal.ZERO : amt;
                if ("PENDING".equals(status)) {
                    String maKey = (e.getCompanyId() != null ? e.getCompanyId() : 0L) + "|"
                            + (e.getProjectId() != null ? e.getProjectId() : 0L) + "|"
                            + (e.getArtistId() != null ? e.getArtistId() : 0L);
                    BigDecimal otherPaid = paidByMovieArtist.getOrDefault(maKey, BigDecimal.ZERO);
                    if (otherPaid.compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal rem = amt.subtract(otherPaid).max(BigDecimal.ZERO);
                        if (rem.compareTo(BigDecimal.ZERO) == 0) {
                            continue;
                        }
                        paid = otherPaid;
                        pending = rem;
                        status = "PARTIALLY_PAID";
                        isPartPaidStatus = true;
                    }
                }
                String paymentType = isAdvPaidStatus
                        ? "Advance Paid"
                        : (isPartPaidStatus
                            ? "Partial / Milestone Paid"
                            : (isAdvance
                                ? (isFullPaid ? "Advance Paid" : "Advance Pending")
                                : (isFullPaid ? "Full Payment Paid" : "Pending Fee")));

                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", "MOV-EXP-" + e.getId());
                row.put("source", "MOVIES");
                row.put("sourceLabel", "Movies");
                row.put("relatedModule", "CASTING_EXPENSE");
                row.put("reference", "EXP-" + e.getId());
                row.put("payerName", co != null ? co.getCompanyName() : "Casting Studio");
                row.put("companyLogoPath", co != null && co.getCompanyLogoPath() != null ? co.getCompanyLogoPath() : "");
                row.put("title", (pr != null ? pr.getProjectTitle() + " — " : "") + (e.getTitle() != null ? e.getTitle() : "Actor Fee"));
                row.put("paymentType", paymentType);
                row.put("totalAmount", amt);
                row.put("advanceAmount", adv);
                row.put("advancePaidAmount", advPaid);
                row.put("paidAmount", paid);
                row.put("pendingAmount", pending);
                row.put("paymentStatus", status);
                row.put("paymentMethod", e.getPaymentMethod() != null ? e.getPaymentMethod() : "UPI");
                java.time.LocalDateTime dt = e.getCreatedAt() != null
                        ? (e.getExpenseDate() != null ? java.time.LocalDateTime.of(e.getExpenseDate(), e.getCreatedAt().toLocalTime()) : e.getCreatedAt())
                        : (e.getExpenseDate() != null ? e.getExpenseDate().atStartOfDay() : null);
                row.put("paymentDate", e.getExpenseDate() != null ? e.getExpenseDate().toString() : (dt != null ? dt.toLocalDate().toString() : ""));
                row.put("paymentDateTime", dt != null ? dt.toString() : "");
                row.put("notes", e.getNotes() != null ? e.getNotes() : "");
                items.add(row);
            }
        }

        // Include Brand Invitations / Monthly Retainer Razorpay payouts
        Optional<TalentProfile> myTalentOpt = talentRepo.findByAccountEmailIgnoreCase(me.getEmail());
        if (myTalentOpt.isPresent()) {
            Map<Long, BrandProfile> brandMap = brandProfileRepo.findAll().stream()
                    .collect(Collectors.toMap(BrandProfile::getId, Function.identity()));
            tools.jackson.databind.ObjectMapper wfMapper = new tools.jackson.databind.ObjectMapper();
            for (HireRequest hr : hireRequestRepo.findByTalentIdOrderBySentAtDesc(myTalentOpt.get().getId())) {
                Map<String, Object> wfMap = new LinkedHashMap<>();
                if (hr.getWorkflowStateJson() != null && !hr.getWorkflowStateJson().isBlank()) {
                    try {
                        wfMap = wfMapper.readValue(hr.getWorkflowStateJson(), new tools.jackson.core.type.TypeReference<Map<String, Object>>() {});
                    } catch (Exception ignored) {}
                }
                BrandProfile bp = hr.getBrandId() != null ? brandMap.get(hr.getBrandId()) : null;
                String brandName = bp != null && bp.getBrandName() != null ? bp.getBrandName() : "Brand Partner";
                String campTitle = hr.getCampaignTitle() != null && !hr.getCampaignTitle().isBlank() ? hr.getCampaignTitle() : "Brand Collaboration";
                boolean addedMonth = false;
                Object rawMonths = wfMap.get("months");
                if (rawMonths instanceof List<?> mList) {
                    for (int idx = 0; idx < mList.size(); idx++) {
                        Object mo = mList.get(idx);
                        if (!(mo instanceof Map<?, ?> mMap)) continue;
                        if (!Boolean.TRUE.equals(mMap.get("payoutReleased"))) continue;
                        addedMonth = true;
                        BigDecimal mAmt = mMap.get("amount") != null ? new BigDecimal(String.valueOf(mMap.get("amount"))) : BigDecimal.ZERO;
                        if (mAmt.compareTo(BigDecimal.ZERO) <= 0) continue;
                        String mLabel = mMap.get("label") != null ? String.valueOf(mMap.get("label")) : ("Month " + (idx + 1));
                        String mInv = mMap.get("invoiceNumber") != null ? String.valueOf(mMap.get("invoiceNumber")) : "";
                        String mRzp = mMap.get("razorpayPaymentId") != null ? String.valueOf(mMap.get("razorpayPaymentId")) : "";
                        Map<String, Object> row = new LinkedHashMap<>();
                        row.put("id", "BRAND-INV-" + hr.getId() + "-M" + (idx + 1));
                        row.put("source", "BRANDS");
                        row.put("sourceLabel", "Brands");
                        row.put("relatedModule", "BRAND_INVITATION_MONTHLY");
                        row.put("reference", !mInv.isBlank() ? mInv : (!mRzp.isBlank() ? mRzp : ("INV-" + hr.getId() + "-M" + (idx + 1))));
                        row.put("payerName", brandName);
                        row.put("companyLogoPath", bp != null && bp.getLogoUrl() != null ? bp.getLogoUrl() : "");
                        row.put("title", campTitle + " (" + mLabel + ")");
                        row.put("paymentType", "Monthly Retainer Paid");
                        row.put("totalAmount", mAmt);
                        row.put("advanceAmount", BigDecimal.ZERO);
                        row.put("advancePaidAmount", BigDecimal.ZERO);
                        row.put("paidAmount", mAmt);
                        row.put("pendingAmount", BigDecimal.ZERO);
                        row.put("paymentStatus", "PAID");
                        row.put("paymentMethod", "RAZORPAY");
                        java.time.LocalDateTime dt = hr.getSentAt();
                        row.put("paymentDate", dt != null ? dt.toLocalDate().toString() : "");
                        row.put("paymentDateTime", dt != null ? dt.toString() : "");
                        row.put("notes", !mRzp.isBlank() ? ("Razorpay: " + mRzp) : "Razorpay Monthly Milestone Payout");
                        items.add(row);
                    }
                }
                if (!addedMonth && (Boolean.TRUE.equals(wfMap.get("payoutReleased")) || hr.getStatus() == HireRequestStatus.COMPLETED)) {
                    BigDecimal amt = hr.getNegotiatedPrice() != null && hr.getNegotiatedPrice().compareTo(BigDecimal.ZERO) > 0
                            ? hr.getNegotiatedPrice() : nonNullAmt(hr.getBudget());
                    if (amt.compareTo(BigDecimal.ZERO) > 0) {
                        String invNo = wfMap.get("invoiceNumber") != null ? String.valueOf(wfMap.get("invoiceNumber")) : "";
                        String rzpId = wfMap.get("razorpayPaymentId") != null ? String.valueOf(wfMap.get("razorpayPaymentId")) : "";
                        Map<String, Object> row = new LinkedHashMap<>();
                        row.put("id", "BRAND-INV-" + hr.getId());
                        row.put("source", "BRANDS");
                        row.put("sourceLabel", "Brands");
                        row.put("relatedModule", "BRAND_INVITATION_PAYOUT");
                        row.put("reference", !invNo.isBlank() ? invNo : (!rzpId.isBlank() ? rzpId : ("INV-" + hr.getId())));
                        row.put("payerName", brandName);
                        row.put("companyLogoPath", bp != null && bp.getLogoUrl() != null ? bp.getLogoUrl() : "");
                        row.put("title", campTitle);
                        row.put("paymentType", "Full Payment Paid");
                        row.put("totalAmount", amt);
                        row.put("advanceAmount", BigDecimal.ZERO);
                        row.put("advancePaidAmount", BigDecimal.ZERO);
                        row.put("paidAmount", amt);
                        row.put("pendingAmount", BigDecimal.ZERO);
                        row.put("paymentStatus", "PAID");
                        row.put("paymentMethod", "RAZORPAY");
                        java.time.LocalDateTime dt = hr.getSentAt();
                        row.put("paymentDate", dt != null ? dt.toLocalDate().toString() : "");
                        row.put("paymentDateTime", dt != null ? dt.toString() : "");
                        row.put("notes", !rzpId.isBlank() ? ("Razorpay: " + rzpId) : "Razorpay Brand Payout");
                        items.add(row);
                    }
                }
            }
            if (razorpayTxRepo != null) {
                Map<Long, HireRequest> myHireMap = hireRequestRepo.findByTalentIdOrderBySentAtDesc(myTalentOpt.get().getId()).stream()
                        .collect(Collectors.toMap(HireRequest::getId, Function.identity(), (a, b) -> a));
                Set<String> seenIds = items.stream().map(r -> String.valueOf(r.get("id"))).collect(Collectors.toSet());
                java.util.regex.Pattern mPat = java.util.regex.Pattern.compile("^brand_inv_m_(\\d+)_(\\d+)$", java.util.regex.Pattern.CASE_INSENSITIVE);
                java.util.regex.Pattern fPat = java.util.regex.Pattern.compile("^brand_inv_(\\d+)$", java.util.regex.Pattern.CASE_INSENSITIVE);
                for (com.example.demo.model.RazorpayPaymentTransaction tx : razorpayTxRepo.findTop100ByOrderByIdDesc()) {
                    if (!"PAID".equalsIgnoreCase(tx.getStatus())) continue;
                    String rcpt = tx.getReceipt() == null ? "" : tx.getReceipt().trim();
                    Long hrId = null;
                    Integer mNum = null;
                    java.util.regex.Matcher mm = mPat.matcher(rcpt);
                    java.util.regex.Matcher fm = fPat.matcher(rcpt);
                    if (mm.matches()) {
                        mNum = Integer.valueOf(mm.group(1));
                        hrId = Long.valueOf(mm.group(2));
                    } else if (fm.matches()) {
                        hrId = Long.valueOf(fm.group(1));
                    }
                    if (hrId == null || !myHireMap.containsKey(hrId)) continue;
                    String rowId = mNum != null ? ("BRAND-INV-" + hrId + "-M" + mNum) : ("BRAND-INV-" + hrId);
                    if (!seenIds.add(rowId)) continue;
                    HireRequest hr = myHireMap.get(hrId);
                    BrandProfile bp = hr.getBrandId() != null ? brandMap.get(hr.getBrandId()) : null;
                    String brandName = bp != null && bp.getBrandName() != null ? bp.getBrandName() : "Brand Partner";
                    String campTitle = hr.getCampaignTitle() != null && !hr.getCampaignTitle().isBlank() ? hr.getCampaignTitle() : "Brand Collaboration";
                    BigDecimal amt = nonNullAmt(tx.getAmountInr());
                    if (amt.compareTo(BigDecimal.ZERO) <= 0) continue;
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rowId);
                    row.put("source", "BRANDS");
                    row.put("sourceLabel", "Brands");
                    row.put("relatedModule", mNum != null ? "BRAND_INVITATION_MONTHLY" : "BRAND_INVITATION_PAYOUT");
                    row.put("reference", tx.getRazorpayPaymentId() != null ? tx.getRazorpayPaymentId() : rcpt);
                    row.put("payerName", brandName);
                    row.put("companyLogoPath", bp != null && bp.getLogoUrl() != null ? bp.getLogoUrl() : "");
                    row.put("title", mNum != null ? (campTitle + " (Month " + mNum + ")") : campTitle);
                    row.put("paymentType", mNum != null ? "Monthly Retainer Paid" : "Full Payment Paid");
                    row.put("totalAmount", amt);
                    row.put("advanceAmount", BigDecimal.ZERO);
                    row.put("advancePaidAmount", BigDecimal.ZERO);
                    row.put("paidAmount", amt);
                    row.put("pendingAmount", BigDecimal.ZERO);
                    row.put("paymentStatus", "PAID");
                    row.put("paymentMethod", "RAZORPAY");
                    java.time.LocalDateTime dt = tx.getVerifiedAt() != null ? tx.getVerifiedAt() : tx.getCreatedAt();
                    row.put("paymentDate", dt != null ? dt.toLocalDate().toString() : "");
                    row.put("paymentDateTime", dt != null ? dt.toString() : "");
                    row.put("notes", "Razorpay: " + (tx.getRazorpayPaymentId() != null ? tx.getRazorpayPaymentId() : tx.getInternalTxnRef()));
                    items.add(row);
                }
            }
        }

        items.sort((a, b) -> {
            String da = String.valueOf(a.getOrDefault("paymentDateTime", ""));
            if (da.isBlank()) da = String.valueOf(a.getOrDefault("paymentDate", ""));
            String db = String.valueOf(b.getOrDefault("paymentDateTime", ""));
            if (db.isBlank()) db = String.valueOf(b.getOrDefault("paymentDate", ""));
            return db.compareTo(da);
        });

        BigDecimal totalContracted = BigDecimal.ZERO;
        BigDecimal advancePaidTotal = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal fullPaidTotal = BigDecimal.ZERO;
        BigDecimal pendingTotal = BigDecimal.ZERO;

        Map<String, Map<String, Object>> bySource = new LinkedHashMap<>();
        for (String src : List.of("EVENTS", "BRANDS", "MOVIES")) {
            Map<String, Object> sMap = new LinkedHashMap<>();
            sMap.put("count", 0);
            sMap.put("invoicesCount", 0);
            sMap.put("totalInr", BigDecimal.ZERO);
            sMap.put("advancePaidInr", BigDecimal.ZERO);
            sMap.put("paidInr", BigDecimal.ZERO);
            sMap.put("pendingInr", BigDecimal.ZERO);
            bySource.put(src, sMap);
        }

        int invoicesReadyCount = 0;
        for (Map<String, Object> row : items) {
            String src = String.valueOf(row.get("source"));
            BigDecimal t = (BigDecimal) row.get("totalAmount");
            BigDecimal ap = (BigDecimal) row.get("advancePaidAmount");
            BigDecimal pd = (BigDecimal) row.get("paidAmount");
            BigDecimal pn = (BigDecimal) row.get("pendingAmount");
            String st = String.valueOf(row.get("paymentStatus"));
            boolean invoiceAvailable = pd != null && pd.compareTo(BigDecimal.ZERO) > 0;
            String rawRef = row.get("reference") == null ? "" : String.valueOf(row.get("reference")).trim();
            String invNo = !rawRef.isEmpty()
                    ? (rawRef.toUpperCase(Locale.ROOT).startsWith("INV-") ? rawRef : "INV-" + rawRef)
                    : "INV-PRO-" + String.valueOf(row.get("id"));
            row.put("invoiceNumber", invNo);
            row.put("invoiceAvailable", invoiceAvailable);
            row.put("invoiceType", invoiceAvailable ? "TAX_INVOICE" : "PROFORMA");
            row.put("invoiceLabel", invoiceAvailable ? "Tax Invoice Ready" : "Proforma / Pending");
            if (invoiceAvailable) invoicesReadyCount++;

            totalContracted = totalContracted.add(t);
            advancePaidTotal = advancePaidTotal.add(ap);
            totalPaid = totalPaid.add(pd);
            if ("PAID".equals(st) || "FULL_PAID".equals(st) || "REIMBURSED".equals(st)) {
                fullPaidTotal = fullPaidTotal.add(pd);
            }
            pendingTotal = pendingTotal.add(pn);

            Map<String, Object> sMap = bySource.get(src);
            if (sMap != null) {
                sMap.put("count", ((Integer) sMap.get("count")) + 1);
                if (invoiceAvailable) {
                    sMap.put("invoicesCount", ((Integer) sMap.get("invoicesCount")) + 1);
                }
                sMap.put("totalInr", ((BigDecimal) sMap.get("totalInr")).add(t));
                sMap.put("advancePaidInr", ((BigDecimal) sMap.get("advancePaidInr")).add(ap));
                sMap.put("paidInr", ((BigDecimal) sMap.get("paidInr")).add(pd));
                sMap.put("pendingInr", ((BigDecimal) sMap.get("pendingInr")).add(pn));
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalRecords", items.size());
        summary.put("invoicesReadyCount", invoicesReadyCount);
        summary.put("totalContractedInr", totalContracted);
        summary.put("advancePaidInr", advancePaidTotal);
        summary.put("fullPaidInr", fullPaidTotal);
        summary.put("totalPaidInr", totalPaid);
        summary.put("pendingInr", pendingTotal);
        summary.put("bySource", bySource);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("summary", summary);
        out.put("payments", items);
        return out;
    }

    private static BigDecimal nonNullAmt(BigDecimal val) {
        return val != null ? val : BigDecimal.ZERO;
    }

    private static String resolvePaymentPayerLogo(
            UserAccount payer,
            String source,
            Map<String, String> castingLogoByEmail,
            Map<String, String> brandLogoByEmail
    ) {
        if (payer == null) return "";
        String email = payer.getEmail() != null ? payer.getEmail().trim().toLowerCase(Locale.ROOT) : "";
        if (!email.isEmpty()) {
            if ("BRANDS".equals(source) && brandLogoByEmail.containsKey(email)) {
                return brandLogoByEmail.get(email);
            }
            if ("MOVIES".equals(source) && castingLogoByEmail.containsKey(email)) {
                return castingLogoByEmail.get(email);
            }
        }
        return PortalBridgeService.buildPhotoUrl(payer.getProfilePhotoFileName());
    }

    @GetMapping("/event-invitations")
    public List<Map<String, Object>> eventInvitations(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        return eventBookingRepository.findByProfessionalOrderByIdDesc(me).stream()
                .map(b -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", b.getId());
                    m.put("bookingCode", b.getBookingCode());
                    m.put("eventName", b.getEvent().getEventName());
                    m.put("eventType", b.getEvent().getEventType());
                    m.put("organizerName", b.getOrganizer().getOrganizationName() != null && !b.getOrganizer().getOrganizationName().isBlank()
                            ? b.getOrganizer().getOrganizationName() : b.getOrganizer().getFullName());
                    m.put("requiredCategory", b.getRequiredCategory());
                    m.put("eventDate", b.getEventDate() != null ? b.getEventDate().toString() : "");
                    m.put("startTime", b.getStartTime() == null ? "" : b.getStartTime());
                    m.put("endTime", b.getEndTime() == null ? "" : b.getEndTime());
                    m.put("location", b.getEventLocation() == null ? "" : b.getEventLocation());
                    m.put("offeredFee", b.getOfferedFee());
                    m.put("counterOfferFee", b.getCounterOfferFee());
                    m.put("requirements", b.getRequirements() == null ? "" : b.getRequirements());
                    m.put("message", b.getMessage() == null ? "" : b.getMessage());
                    m.put("status", b.getStatus());
                    m.put("eventId", b.getEvent().getId());
                    m.put("eventStatus", b.getEvent().getStatus());
                    boolean completed = "COMPLETED".equalsIgnoreCase(b.getStatus())
                            || ("COMPLETED".equalsIgnoreCase(b.getEvent().getStatus())
                                && Set.of("ACCEPTED", "CONFIRMED").contains(String.valueOf(b.getStatus()).toUpperCase(Locale.ROOT)));
                    boolean attended = "COMPLETED".equalsIgnoreCase(b.getStatus())
                            || Set.of("ACCEPTED", "CONFIRMED").contains(String.valueOf(b.getStatus()).toUpperCase(Locale.ROOT));
                    m.put("completed", completed);
                    m.put("attended", attended);
                    m.put("reviewEligible", completed);
                    m.put("createdAt", b.getCreatedAt() != null ? b.getCreatedAt().toString() : "");
                    m.put("invitedAt", b.getCreatedAt() != null ? b.getCreatedAt().toString() : "");
                    m.put("updatedAt", b.getUpdatedAt() != null ? b.getUpdatedAt().toString() : "");
                    m.put("imageUrl", com.example.demo.service.EventManagementService.resolveCoverUrl(b.getEvent()));
                    m.put("photos", com.example.demo.service.EventManagementService.toPhotoUrls(b.getEvent()));
                    m.put("videos", com.example.demo.service.EventManagementService.toVideoUrls(b.getEvent()));
                    return m;
                })
                .toList();
    }

    @PostMapping("/event-invitations/{id}/respond")
    public Map<String, Object> respondEventInvitation(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        EventProfessionalBooking b = eventBookingRepository.findByIdAndProfessional(id, me)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event booking invitation not found."));
        String status = str(body.get("status")).toUpperCase(Locale.ROOT);
        if (!Set.of("ACCEPTED", "REJECTED", "COUNTEROFFER").contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported response status.");
        }
        if ("COUNTEROFFER".equals(status) && body.get("counterOfferFee") != null) {
            b.setCounterOfferFee(new BigDecimal(String.valueOf(body.get("counterOfferFee"))));
        }
        String note = str(body.get("note"));
        if (!note.isBlank()) b.setMessage(note);
        b.setStatus(status);
        b.setUpdatedAt(LocalDateTime.now());
        EventProfessionalBooking saved = eventBookingRepository.save(b);
        if (availabilitySyncService != null) {
            availabilitySyncService.syncForUser(me);
        }

        vendorNotificationRepository.save(new VendorNotification(
                saved.getOrganizer(),
                "Professional Response (" + saved.getBookingCode() + ")",
                me.getFullName() + " responded " + status + " for " + saved.getEvent().getEventName() + ".",
                "PROF_BOOKING_RESPONSE",
                saved.getId()
        ));
        return Map.of("id", saved.getId(), "status", saved.getStatus());
    }

    @GetMapping("/brand-invitations")
    public List<Map<String, Object>> brandInvitations(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        Optional<TalentProfile> talentOpt = talentRepo.findByAccountEmailIgnoreCase(me.getEmail());
        if (talentOpt.isEmpty()) return List.of();

        Map<Long, BrandProfile> brands = brandProfileRepo.findAll().stream()
                .collect(Collectors.toMap(BrandProfile::getId, Function.identity()));
        Map<Long, Campaign> campaigns = campaignRepo.findAll().stream()
                .collect(Collectors.toMap(Campaign::getId, Function.identity()));

        return hireRequestRepo.findByTalentIdOrderBySentAtDesc(talentOpt.get().getId()).stream()
                .map(r -> {
                    BrandProfile brand = brands.get(r.getBrandId());
                    Campaign campaign = r.getCampaignId() != null ? campaigns.get(r.getCampaignId()) : null;
                    Map<String, Object> company = toBrandCompanyMap(brand);
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", r.getId());
                    m.put("brandId", r.getBrandId());
                    m.put("brandName", company.get("brandName"));
                    m.put("company", company);
                    m.put("campaignId", r.getCampaignId());
                    m.put("campaignTitle", r.getCampaignTitle() != null && !r.getCampaignTitle().isBlank()
                            ? r.getCampaignTitle()
                            : (campaign != null ? campaign.getTitle() : "Brand Collaboration"));
                    m.put("shootType", campaign != null && campaign.getShootType() != null ? campaign.getShootType() : "Brand Campaign");
                    String workMode = r.getWorkMode() != null && !r.getWorkMode().isBlank()
                            ? r.getWorkMode()
                            : (campaign != null && campaign.getShootCity() != null && !campaign.getShootCity().isBlank() ? campaign.getShootCity() : "Remote");
                    m.put("city", workMode);
                    m.put("workMode", workMode);
                    BigDecimal resolvedBudget = r.getBudget() != null && r.getBudget().compareTo(BigDecimal.ZERO) > 0
                            ? r.getBudget()
                            : (campaign != null && campaign.getBudgetPerTalent() != null ? campaign.getBudgetPerTalent() : BigDecimal.ZERO);
                    m.put("budgetPerTalent", resolvedBudget);
                    m.put("budget", resolvedBudget);
                    String resolvedDeliverables = r.getDeliverables() != null && !r.getDeliverables().isBlank()
                            ? r.getDeliverables()
                            : (campaign != null && campaign.getDeliverables() != null ? campaign.getDeliverables() : "");
                    m.put("deliverables", resolvedDeliverables);
                    m.put("message", r.getMessage() == null ? "" : r.getMessage());
                    m.put("negotiatedPrice", r.getNegotiatedPrice());
                    m.put("negotiationNote", r.getNegotiationNote() == null ? "" : r.getNegotiationNote());
                    m.put("requiresPhysicalShipment", r.isRequiresPhysicalShipment());
                    m.put("draftUrl", r.getDraftUrl() == null ? "" : r.getDraftUrl());
                    m.put("collaborationCategory", r.getCollaborationCategory());
                    m.put("paymentStructure", r.getPaymentStructure());
                    m.put("contractRequired", r.isContractRequired());
                    m.put("contractId", r.getContractId());
                    m.put("categoryDetailsJson", r.getCategoryDetailsJson());
                    m.put("workflowStateJson", r.getWorkflowStateJson());
                    boolean includeGst = true;
                    if (r.getCategoryDetailsJson() != null && !r.getCategoryDetailsJson().isBlank()) {
                        try {
                            tools.jackson.databind.ObjectMapper jm = new tools.jackson.databind.ObjectMapper();
                            Map<String, Object> dm = jm.readValue(r.getCategoryDetailsJson(), new tools.jackson.core.type.TypeReference<Map<String, Object>>() {});
                            if (dm.containsKey("gstApplicable")) {
                                includeGst = Boolean.TRUE.equals(dm.get("gstApplicable")) || "true".equalsIgnoreCase(String.valueOf(dm.get("gstApplicable")));
                            }
                        } catch (Exception ignored) {}
                    }
                    m.put("includeGst", includeGst);
                    m.put("status", r.getStatus().name());
                    m.put("sentAt", r.getSentAt() != null ? r.getSentAt().toString() : "");
                    m.put("createdAt", r.getSentAt() != null ? r.getSentAt().toString() : "");
                    Object brandUserIdObj = company.get("brandUserId");
                    if (brandUserIdObj instanceof Long brandUserId && chatMessageRepository != null) {
                        userAccountRepository.findById(brandUserId).ifPresent(brandUser -> {
                            boolean isBlocked = false;
                            boolean blockedByMe = false;
                            if (networkConnectionRepository != null) {
                                List<NetworkConnection> between = networkConnectionRepository.findBetweenUsers(me, brandUser);
                                NetworkConnection blk = between.stream()
                                        .filter(nc -> "BLOCKED".equalsIgnoreCase(nc.getStatus()))
                                        .findFirst().orElse(null);
                                if (blk != null) {
                                    isBlocked = true;
                                    blockedByMe = blk.getRequester() != null && blk.getRequester().getId().equals(me.getId());
                                } else if (between.isEmpty()) {
                                    NetworkConnection nc = new NetworkConnection();
                                    nc.setRequester(brandUser);
                                    nc.setRecipient(me);
                                    nc.setStatus("ACCEPTED");
                                    nc.setCreatedAt(LocalDateTime.now());
                                    nc.setRespondedAt(LocalDateTime.now());
                                    try { networkConnectionRepository.save(nc); } catch (Exception ignored) {}
                                }
                            }
                            m.put("blocked", isBlocked);
                            m.put("blockedByMe", blockedByMe);
                            m.put("blockedByOther", isBlocked && !blockedByMe);
                            List<ChatMessage> conv = chatMessageRepository.findConversation(me, brandUser);
                            m.put("chatCount", conv.size());
                            if (!conv.isEmpty()) {
                                ChatMessage last = conv.get(conv.size() - 1);
                                m.put("latestChatMessage", last.getSender().getFullName() + ": " + last.getMessageText());
                                m.put("latestChatSentAt", last.getSentAt() != null ? last.getSentAt().toString() : "");
                            }
                        });
                    }
                    return m;
                })
                .toList();
    }

    @GetMapping("/brands/{brandId}")
    public Map<String, Object> brandCompanyDetails(@PathVariable("brandId") Long brandId, HttpServletRequest request) {
        requireProfessional(request);
        BrandProfile brand = brandProfileRepo.findById(brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand company not found."));
        return toBrandCompanyMap(brand);
    }

    private Map<String, Object> toBrandCompanyMap(BrandProfile brand) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (brand == null) {
            m.put("brandId", null);
            m.put("brandName", "Brand Partner");
            m.put("verified", false);
            return m;
        }
        UserAccount account = brand.getAccountEmail() != null
                ? userAccountRepository.findByEmailAndRole(brand.getAccountEmail().trim().toLowerCase(Locale.ROOT), UserRole.BRAND)
                        .or(() -> userAccountRepository.findByEmailAndRole(brand.getAccountEmail(), UserRole.BRAND))
                        .orElse(null)
                : null;
        String brandName = brand.getBrandName() != null && !brand.getBrandName().isBlank()
                ? brand.getBrandName()
                : (account != null && account.getOrganizationName() != null && !account.getOrganizationName().isBlank()
                        ? account.getOrganizationName() : "Brand Partner");
        m.put("brandId", brand.getId());
        m.put("brandUserId", account != null ? account.getId() : null);
        m.put("brandName", brandName);
        m.put("legalEntityName", brand.getLegalEntityName() == null ? "" : brand.getLegalEntityName());
        m.put("companyType", brand.getCompanyType() == null ? "" : brand.getCompanyType());
        m.put("industryCategory", brand.getIndustryCategory() == null ? "" : brand.getIndustryCategory());
        m.put("establishedYear", brand.getEstablishedYear());
        m.put("aboutCompany", brand.getAboutCompany() == null ? "" : brand.getAboutCompany());
        m.put("websiteUrl", brand.getWebsiteUrl() == null ? "" : brand.getWebsiteUrl());
        m.put("instagramHandle", brand.getInstagramHandle() == null ? "" : brand.getInstagramHandle());
        m.put("contactDesignation", brand.getContactDesignation() == null ? "" : brand.getContactDesignation());
        m.put("billingState", brand.getBillingState() == null ? "" : brand.getBillingState());
        m.put("logoUrl", brand.getLogoUrl() == null ? "" : brand.getLogoUrl());
        m.put("planType", brand.getPlanType() != null ? brand.getPlanType().name() : "FREE");
        m.put("contactEmail", brand.getAccountEmail() != null ? brand.getAccountEmail() : (account != null ? account.getEmail() : ""));
        m.put("contactName", account != null && account.getFullName() != null ? account.getFullName() : "");
        m.put("phone", account != null && account.getPhone() != null ? account.getPhone() : "");
        m.put("city", account != null && account.getCity() != null ? account.getCity() : "");
        m.put("verified", account != null && account.getVerificationStatus() == VerificationStatus.APPROVED);
        m.put("referralCode", account != null && account.getReferralCode() != null ? account.getReferralCode() : "");
        return m;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ChatMessageRepository chatMessageRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private NetworkConnectionRepository networkConnectionRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.repository.NotificationRepository brandNotificationRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.repository.ProductSeedingShipmentRepository shipmentRepo;

    @jakarta.annotation.PostConstruct
    public void ensureHireRequestStatusColumn() {
        if (jdbcTemplate == null) return;
        try {
            jdbcTemplate.execute("ALTER TABLE hire_requests MODIFY COLUMN status VARCHAR(40) NOT NULL DEFAULT 'PENDING_RESPONSE'");
        } catch (Exception ignored) {
            // Ignored on non-MySQL dialects (e.g. H2 in tests)
        }
        try {
            jdbcTemplate.execute("ALTER TABLE hire_requests MODIFY COLUMN contract_required BIT(1) NOT NULL DEFAULT 0");
        } catch (Exception ignored) {}
    }

    @PostMapping("/brand-invitations/{id}/respond")
    public Map<String, Object> respondBrandInvitation(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        TalentProfile talent = talentRepo.findByAccountEmailIgnoreCase(me.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Creator profile not found."));
        HireRequest hire = hireRequestRepo.findById(id)
                .filter(r -> Objects.equals(r.getTalentId(), talent.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand invitation not found."));
        String action = String.valueOf(body.getOrDefault("status", "ACCEPTED")).trim().toUpperCase(Locale.ROOT);
        if ("NEGOTIATING".equals(action) || "COUNTEROFFER".equals(action)) {
            Object rawPrice = body.get("revisedPrice") != null ? body.get("revisedPrice")
                    : (body.get("negotiatedPrice") != null ? body.get("negotiatedPrice") : body.get("counterOfferFee"));
            BigDecimal revised;
            try {
                revised = rawPrice == null || String.valueOf(rawPrice).isBlank()
                        ? BigDecimal.ZERO : new BigDecimal(String.valueOf(rawPrice).trim());
            } catch (NumberFormatException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid revised price.");
            }
            if (revised.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Revised price must be greater than zero.");
            }
            String note = strOrNull(body.get("note"));
            hire.setStatus(HireRequestStatus.NEGOTIATING);
            hire.setNegotiatedPrice(revised);
            hire.setNegotiationNote(note);
        } else {
            hire.setStatus("DECLINED".equals(action) ? HireRequestStatus.DECLINED : HireRequestStatus.ACCEPTED);
        }
        HireRequest saved = hireRequestRepo.save(hire);
        String shippingAddress = strOrNull(body.get("shippingAddress"));
        String shipCity = strOrNull(body.get("city"));
        String shipState = strOrNull(body.get("state"));
        String pinCode = strOrNull(body.get("pinCode"));
        String contactNumber = strOrNull(body.get("contactNumber"));
        String fullFormattedAddress = shippingAddress != null ? shippingAddress.trim() : "";
        if (!fullFormattedAddress.isBlank()) {
            if (shipCity != null && !shipCity.isBlank() && !fullFormattedAddress.toLowerCase(Locale.ROOT).contains(shipCity.trim().toLowerCase(Locale.ROOT))) {
                fullFormattedAddress += ", " + shipCity.trim();
            }
            if (shipState != null && !shipState.isBlank() && !fullFormattedAddress.toLowerCase(Locale.ROOT).contains(shipState.trim().toLowerCase(Locale.ROOT))) {
                fullFormattedAddress += ", " + shipState.trim();
            }
        }
        if (saved.getStatus() == HireRequestStatus.ACCEPTED) {
            boolean hasGstFields = body.containsKey("creatorGstApplicable") || body.containsKey("creatorGstRegistered")
                    || body.containsKey("creatorGstin") || body.containsKey("gstAmount")
                    || body.containsKey("finalTotalAmount") || body.containsKey("finalPayableAmount") || body.containsKey("totalPayable");
            boolean hasAddrFields = !fullFormattedAddress.isBlank() || pinCode != null || contactNumber != null;
            if (hasGstFields || hasAddrFields || saved.getContractId() == null || saved.isContractRequired()) {
                try {
                    tools.jackson.databind.ObjectMapper jm = new tools.jackson.databind.ObjectMapper();
                    Map<String, Object> wfMap = (saved.getWorkflowStateJson() != null && !saved.getWorkflowStateJson().isBlank())
                            ? jm.readValue(saved.getWorkflowStateJson(), new tools.jackson.core.type.TypeReference<Map<String, Object>>() {})
                            : new LinkedHashMap<>();
                    if (saved.getContractId() == null && brandContractService != null) {
                        try {
                            Long autoCtrId = brandContractService.ensureContractForAcceptedInvitation(saved);
                            if (autoCtrId != null) {
                                saved.setContractId(autoCtrId);
                                saved.setContractRequired(true);
                                wfMap.put("contractId", autoCtrId);
                                wfMap.put("contractStatus", "PENDING_SIGNATURE");
                                wfMap.put("contractSigned", false);
                            }
                        } catch (Exception ignored) {}
                    }
                    String existingCtrSt = wfMap.get("contractStatus") != null ? String.valueOf(wfMap.get("contractStatus")).trim().toUpperCase(Locale.ROOT) : "";
                    if (existingCtrSt.isEmpty() && !Boolean.TRUE.equals(wfMap.get("contractSigned"))) {
                        wfMap.put("contractStatus", "AWAITING_BRAND_CONTRACT");
                        wfMap.put("contractSigned", false);
                    }
                    Object rawGst = body.containsKey("creatorGstApplicable") ? body.get("creatorGstApplicable") : body.get("creatorGstRegistered");
                    if (rawGst != null) {
                        boolean reg = Boolean.TRUE.equals(rawGst) || "true".equalsIgnoreCase(String.valueOf(rawGst));
                        wfMap.put("creatorGstRegistered", reg);
                        wfMap.put("creatorGstApplicable", reg);
                    }
                    if (body.get("creatorGstin") != null) {
                        wfMap.put("creatorGstin", String.valueOf(body.get("creatorGstin")).trim().toUpperCase(Locale.ROOT));
                    }
                    if (body.get("gstAmount") != null) {
                        wfMap.put("gstAmount", body.get("gstAmount"));
                    }
                    Object rawTotal = body.get("finalTotalAmount") != null ? body.get("finalTotalAmount")
                            : (body.get("finalPayableAmount") != null ? body.get("finalPayableAmount") : body.get("totalPayable"));
                    if (rawTotal != null) {
                        wfMap.put("totalPayable", rawTotal);
                        wfMap.put("finalTotalAmount", rawTotal);
                        wfMap.put("finalPayableAmount", rawTotal);
                    }
                    if (!fullFormattedAddress.isBlank()) wfMap.put("shippingAddress", fullFormattedAddress);
                    if (pinCode != null && !pinCode.isBlank()) wfMap.put("pinCode", pinCode.trim());
                    if (contactNumber != null && !contactNumber.isBlank()) wfMap.put("contactNumber", contactNumber.trim());
                    saved.setWorkflowStateJson(jm.writeValueAsString(wfMap));
                    saved = hireRequestRepo.save(saved);
                } catch (Exception ignored) {}
            }
            if (!fullFormattedAddress.isBlank()) {
                me.setShippingAddress(fullFormattedAddress);
                userAccountRepository.save(me);
            }
            if (shipmentService != null) {
                shipmentService.unlockForAcceptedInvitation(saved);
            }
            if (shipmentRepo != null && (!fullFormattedAddress.isBlank() || pinCode != null || contactNumber != null)) {
                final String finalAddr = fullFormattedAddress;
                shipmentRepo.findByInvitationId(saved.getId()).ifPresent(sh -> {
                    if (!finalAddr.isBlank()) sh.setShippingAddress(finalAddr);
                    if (pinCode != null && !pinCode.isBlank()) sh.setPinCode(pinCode.trim());
                    if (contactNumber != null && !contactNumber.isBlank()) sh.setContactNumber(contactNumber.trim());
                    sh.setAddressUnlocked(true);
                    shipmentRepo.save(sh);
                });
            }
            if (brandNotificationRepo != null && saved.getBrandId() != null) {
                com.talentplatform.brand.model.Notification bn = new com.talentplatform.brand.model.Notification();
                bn.setBrandId(saved.getBrandId());
                bn.setType("INVITATION_ACCEPTED");
                String creatorName = talent.getFullName() != null ? talent.getFullName() : me.getFullName();
                String campName = saved.getCampaignTitle() != null ? saved.getCampaignTitle() : "Brand Collaboration";
                String addrSuffix = (shippingAddress != null && !shippingAddress.isBlank())
                        ? " — Delivery Address: " + shippingAddress.trim() + (pinCode != null && !pinCode.isBlank() ? " (" + pinCode.trim() + ")" : "")
                        : "";
                bn.setMessage(creatorName + " accepted your invitation for " + campName + "." + addrSuffix);
                brandNotificationRepo.save(bn);
            }
        }
        if (availabilitySyncService != null) {
            availabilitySyncService.syncForUser(me);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", saved.getId());
        out.put("status", saved.getStatus().name());
        out.put("negotiatedPrice", saved.getNegotiatedPrice());
        out.put("negotiationNote", saved.getNegotiationNote() == null ? "" : saved.getNegotiationNote());
        return out;
    }

    @PatchMapping("/brand-invitations/{id}/workflow")
    public Map<String, Object> updateCreatorInvitationWorkflow(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount me = requireProfessional(request);
        TalentProfile talent = talentRepo.findByAccountEmailIgnoreCase(me.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Creator profile not found."));
        HireRequest hire = hireRequestRepo.findById(id)
                .filter(r -> Objects.equals(r.getTalentId(), talent.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand invitation not found."));
        if (body.containsKey("draftUrl")) {
            hire.setDraftUrl(strOrNull(body.get("draftUrl")));
        }
        if (body.containsKey("workflowStateJson")) {
            Object rawWf = body.get("workflowStateJson");
            hire.setWorkflowStateJson(rawWf != null ? String.valueOf(rawWf) : null);
        }
        HireRequest saved = hireRequestRepo.save(hire);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", saved.getId());
        out.put("status", saved.getStatus().name());
        out.put("draftUrl", saved.getDraftUrl() == null ? "" : saved.getDraftUrl());
        out.put("workflowStateJson", saved.getWorkflowStateJson());
        return out;
    }

    @PostMapping(value = "/brand-invitations/{id}/upload-draft", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadCreatorDraftVideo(
            @PathVariable("id") Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "kind", defaultValue = "draft") String kind,
            HttpServletRequest request
    ) throws IOException {
        UserAccount me = requireProfessional(request);
        TalentProfile talent = talentRepo.findByAccountEmailIgnoreCase(me.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Creator profile not found."));
        HireRequest hire = hireRequestRepo.findById(id)
                .filter(r -> Objects.equals(r.getTalentId(), talent.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand invitation not found."));
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a file to upload.");
        }
        boolean isFinalUpload = "final".equalsIgnoreCase(kind) || "live".equalsIgnoreCase(kind);
        Files.createDirectories(VIDEO_DIR);
        String prefix = isFinalUpload ? "final_" : "draft_";
        String safeName = prefix + id + "_" + UUID.randomUUID() + "_" + sanitizeFilename(file.getOriginalFilename(), isFinalUpload ? "final.mp4" : "draft.mp4");
        Files.copy(file.getInputStream(), VIDEO_DIR.resolve(safeName), StandardCopyOption.REPLACE_EXISTING);
        String uploadedUrl = "/api/professional/videos/file/" + safeName;
        if (!isFinalUpload) {
            hire.setDraftUrl(uploadedUrl);
        }
        try {
            tools.jackson.databind.ObjectMapper mapper = new tools.jackson.databind.ObjectMapper();
            Map<String, Object> wfMap = (hire.getWorkflowStateJson() != null && !hire.getWorkflowStateJson().isBlank())
                    ? mapper.readValue(hire.getWorkflowStateJson(), new tools.jackson.core.type.TypeReference<Map<String, Object>>() {})
                    : new LinkedHashMap<>();
            if (isFinalUpload) {
                wfMap.put("finalVideoUrl", uploadedUrl);
                wfMap.put("finalUploadedAt", java.time.Instant.now().toString());
            } else {
                wfMap.put("draftVideoUrl", uploadedUrl);
                if (!"APPROVED".equalsIgnoreCase(String.valueOf(wfMap.getOrDefault("draftStatus", "")))) {
                    wfMap.put("draftStatus", "SUBMITTED");
                }
            }
            hire.setWorkflowStateJson(mapper.writeValueAsString(wfMap));
        } catch (Exception ignored) {}
        HireRequest saved = hireRequestRepo.save(hire);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", saved.getId());
        out.put("status", saved.getStatus().name());
        out.put("draftUrl", saved.getDraftUrl() == null ? "" : saved.getDraftUrl());
        if (isFinalUpload) {
            out.put("finalVideoUrl", uploadedUrl);
        } else {
            out.put("draftVideoUrl", uploadedUrl);
        }
        out.put("workflowStateJson", saved.getWorkflowStateJson());
        return out;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AccountPreferenceAlertService accountPreferenceAlertService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private com.talentplatform.brand.service.ProductSeedingShipmentService shipmentService;

    @PutMapping("/settings")
    public Map<String, Object> updateSettings(@RequestBody Map<String, Boolean> body, HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        boolean prevEmailAlerts = me.isEmailAlerts();
        boolean prevAuditionReminders = me.isAuditionReminders();
        if (body.containsKey("publicProfile")) me.setPublicProfile(Boolean.TRUE.equals(body.get("publicProfile")));
        if (body.containsKey("emailAlerts")) me.setEmailAlerts(Boolean.TRUE.equals(body.get("emailAlerts")));
        if (body.containsKey("auditionReminders")) me.setAuditionReminders(Boolean.TRUE.equals(body.get("auditionReminders")));
        UserAccount saved = userAccountRepository.save(me);

        Map<String, Object> out = new LinkedHashMap<>(portalBridgeService.toSessionUserMap(saved));
        List<String> msgs = new ArrayList<>();
        if (accountPreferenceAlertService != null) {
            if (!prevEmailAlerts && saved.isEmailAlerts()) {
                Map<String, Object> digestRes = accountPreferenceAlertService.sendOpportunityDigestForUser(saved, true);
                if (digestRes.get("message") != null) msgs.add(String.valueOf(digestRes.get("message")));
            }
            if (!prevAuditionReminders && saved.isAuditionReminders()) {
                Map<String, Object> remRes = accountPreferenceAlertService.checkAuditionRemindersForUser(saved);
                if (remRes.get("message") != null) msgs.add(String.valueOf(remRes.get("message")));
            }
        }
        if (body.containsKey("publicProfile") && !saved.isPublicProfile()) {
            msgs.add("Public Talent Profile hidden from Casting Director discovery.");
        } else if (body.containsKey("publicProfile") && saved.isPublicProfile() && msgs.isEmpty()) {
            msgs.add("Public Talent Profile is now visible to verified Casting Directors.");
        }
        if (!msgs.isEmpty()) out.put("actionMessage", String.join(" ", msgs));
        return out;
    }

    @PostMapping("/settings/send-digest")
    public Map<String, Object> triggerOpportunityDigest(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        if (accountPreferenceAlertService == null) {
            return Map.of("sent", false, "message", "Alert service unavailable.");
        }
        return accountPreferenceAlertService.sendOpportunityDigestForUser(me, true);
    }

    @PostMapping("/settings/check-reminders")
    public Map<String, Object> triggerAuditionReminders(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        if (accountPreferenceAlertService == null) {
            return Map.of("checked", false, "message", "Reminder service unavailable.");
        }
        return accountPreferenceAlertService.checkAuditionRemindersForUser(me);
    }

    @GetMapping("/notifications")
    public List<Map<String, Object>> listMyNotifications(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        return vendorNotificationRepository.findByRecipientOrderByCreatedAtDesc(me).stream().map(n -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", n.getId());
            m.put("title", n.getTitle());
            m.put("message", n.getMessage());
            m.put("type", n.getType());
            m.put("referenceId", n.getReferenceId());
            m.put("readFlag", n.isReadFlag());
            m.put("createdAt", n.getCreatedAt());
            return m;
        }).toList();
    }

    @PostMapping("/notifications/{id}/read")
    public Map<String, Object> markMyNotificationRead(@PathVariable Long id, HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        VendorNotification n = vendorNotificationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found."));
        if (!n.getRecipient().getId().equals(me.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        n.setReadFlag(true);
        vendorNotificationRepository.save(n);
        return Map.of("read", true);
    }

    @PostMapping("/notifications/read-all")
    public Map<String, Object> markAllMyNotificationsRead(HttpServletRequest request) {
        UserAccount me = requireProfessional(request);
        List<VendorNotification> list = vendorNotificationRepository.findByRecipientOrderByCreatedAtDesc(me);
        list.forEach(n -> n.setReadFlag(true));
        vendorNotificationRepository.saveAll(list);
        return Map.of("readAll", true);
    }

    private UserAccount requireProfessional(HttpServletRequest request) {
        return sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
    }

    private List<Long> findAllArtistIdsForUser(UserAccount me) {
        String email = me != null && me.getEmail() != null ? me.getEmail().trim() : "";
        if (email.isEmpty()) return List.of();
        return artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(email).stream()
                .map(ArtistProfile::getId)
                .toList();
    }

    private Map<String, Object> toVideoMap(ProfessionalVideo v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", v.getId());
        m.put("title", v.getTitle());
        m.put("category", v.getCategory());
        m.put("videoUrl", v.getVideoUrl());
        m.put("durationLabel", v.getDurationLabel());
        m.put("videoType", v.getVideoType() != null ? v.getVideoType() : "PORTFOLIO");
        m.put("companyName", v.getCompanyName() != null ? v.getCompanyName() : "");
        m.put("description", v.getDescription() != null ? v.getDescription() : "");
        m.put("uploadedAt", v.getUploadedAt() != null ? v.getUploadedAt().toLocalDate().toString() : "");
        return m;
    }

    private static String computeExperienceFromDob(String dobStr, Integer actingStartAge) {
        if (dobStr == null || dobStr.isBlank()) return null;
        try {
            LocalDate dob = LocalDate.parse(dobStr.trim());
            int age = java.time.Period.between(dob, LocalDate.now()).getYears();
            if (age < 0) return null;
            int start = (actingStartAge != null && actingStartAge >= 1 && actingStartAge <= age)
                    ? actingStartAge : Math.min(age, 18);
            int years = Math.max(0, age - start);
            if (years <= 1) return "Fresher (0-1 years)";
            if (years <= 3) return "Intermediate (1-3 years)";
            if (years <= 7) return "Experienced (3-7 years)";
            return "Senior / Veteran (7+ years)";
        } catch (Exception ex) {
            return null;
        }
    }

    private static String sanitizeFilename(String original, String fallback) {
        String name = (original == null || original.isBlank()) ? fallback : Path.of(original).getFileName().toString();
        return name.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static String strOrNull(Object o) {
        String s = str(o);
        return s.isEmpty() ? null : s;
    }
}
