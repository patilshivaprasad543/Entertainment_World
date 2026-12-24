package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.TalentProfileRepository;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.repository.ArtistProfileRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class AutoMatchedPromotionService {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};
    private static final TypeReference<List<String>> LIST_TYPE = new TypeReference<>() {};

    private final PromotionPostRepository postRepo;
    private final AutoMatchRequestRepository matchRepo;
    private final PromotionApplicationRepository appRepo;
    private final PromotionMessageRepository msgRepo;
    private final PromotionAgreementRepository agrRepo;
    private final PromotionPaymentRepository payRepo;
    private final UserAccountRepository userRepo;
    private final TalentProfileRepository talentRepo;
    private final ArtistProfileRepository artistRepo;
    private final ProductionHouseVerificationService phVerificationService;
    private final RazorpayGatewayClient gatewayClient;
    private final RazorpayWebhookLogRepository webhookLogRepo;
    private final Environment env;
    private final ObjectMapper objectMapper;
    private final String uploadDir;

    public AutoMatchedPromotionService(
            PromotionPostRepository postRepo,
            AutoMatchRequestRepository matchRepo,
            PromotionApplicationRepository appRepo,
            PromotionMessageRepository msgRepo,
            PromotionAgreementRepository agrRepo,
            PromotionPaymentRepository payRepo,
            UserAccountRepository userRepo,
            TalentProfileRepository talentRepo,
            ArtistProfileRepository artistRepo,
            ProductionHouseVerificationService phVerificationService,
            RazorpayGatewayClient gatewayClient,
            RazorpayWebhookLogRepository webhookLogRepo,
            Environment env,
            ObjectMapper objectMapper,
            @Value("${app.upload.dir:./uploads}") String uploadDir
    ) {
        this.postRepo = postRepo;
        this.matchRepo = matchRepo;
        this.appRepo = appRepo;
        this.msgRepo = msgRepo;
        this.agrRepo = agrRepo;
        this.payRepo = payRepo;
        this.userRepo = userRepo;
        this.talentRepo = talentRepo;
        this.artistRepo = artistRepo;
        this.phVerificationService = phVerificationService;
        this.gatewayClient = gatewayClient;
        this.webhookLogRepo = webhookLogRepo;
        this.env = env;
        this.objectMapper = objectMapper;
        this.uploadDir = uploadDir;
    }

    // ==================== 1. PRODUCTION HOUSE: CREATE, PUBLISH & AUTO-MATCH ====================

    @Transactional
    public Map<String, Object> createAndPublishPost(
            UserAccount phUser,
            String movieTitle,
            String promotionStage,
            String eventDate,
            String eventTime,
            String venue,
            String description,
            int minFollowers,
            int minAvgLikes,
            int minPosts,
            String targetLanguage,
            String targetRole,
            MultipartFile posterFile,
            List<MultipartFile> eventPhotos
    ) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        if (!StringUtils.hasText(movieTitle)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Movie title is required.");
        }
        String stage = StringUtils.hasText(promotionStage) ? promotionStage.trim() : "Teaser Launch";
        String role = StringUtils.hasText(targetRole) ? targetRole.trim().toUpperCase(Locale.ROOT) : "ALL";
        if (!Set.of("ALL", "ACTOR", "INFLUENCER").contains(role)) role = "ALL";

        PromotionPost post = new PromotionPost();
        post.setPostCode("MPP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        post.setProductionHouseId(ph.getId());
        post.setProductionHouseName(ph.getCompanyName() != null ? ph.getCompanyName() : phUser.getFullName());
        post.setMovieTitle(movieTitle.trim());
        post.setPromotionStage(stage);
        post.setEventDate(safe(eventDate));
        post.setEventTime(safe(eventTime));
        post.setVenue(safe(venue));
        post.setDescription(safe(description));
        post.setMinFollowers(Math.max(0, minFollowers));
        post.setMinAvgLikes(Math.max(0, minAvgLikes));
        post.setMinPosts(Math.max(0, minPosts));
        post.setTargetLanguage(safe(targetLanguage));
        post.setTargetRole(role);
        post.setStatus("PUBLISHED");
        post.setCreatedAt(LocalDateTime.now());
        post.setUpdatedAt(LocalDateTime.now());

        if (posterFile != null && !posterFile.isEmpty()) {
            post.setPosterUrl(storeFile(posterFile, "promo-posters"));
        }
        List<String> photoUrls = new ArrayList<>();
        if (eventPhotos != null) {
            for (MultipartFile f : eventPhotos) {
                if (f != null && !f.isEmpty()) {
                    photoUrls.add(storeFile(f, "promo-photos"));
                }
            }
        }
        post.setEventPhotosJson(toJson(photoUrls));
        post = postRepo.save(post);

        // Auto-match engine — never expose unmatched profiles to the Production House
        int matched = runAutoMatch(post);
        post.setMatchedCount(matched);
        post.setUpdatedAt(LocalDateTime.now());
        post = postRepo.save(post);

        Map<String, Object> out = toPostMap(post, 0);
        out.put("matchedCount", matched);
        return out;
    }

    private int runAutoMatch(PromotionPost post) {
        Map<String, TalentProfile> talentByEmail = new HashMap<>();
        for (TalentProfile t : talentRepo.findAll()) {
            if (t.getAccountEmail() != null && !t.getAccountEmail().isBlank()) {
                talentByEmail.putIfAbsent(normEmail(t.getAccountEmail()), t);
            }
        }
        Map<String, ArtistProfile> artistByEmail = new HashMap<>();
        for (ArtistProfile a : artistRepo.findAll()) {
            if (a.getEmail() != null && !a.getEmail().isBlank()) {
                artistByEmail.putIfAbsent(normEmail(a.getEmail()), a);
            }
        }

        List<UserRole> roles = switch (post.getTargetRole()) {
            case "ACTOR" -> List.of(UserRole.ACTOR);
            case "INFLUENCER" -> List.of(UserRole.INFLUENCER);
            default -> List.of(UserRole.ACTOR, UserRole.INFLUENCER);
        };

        String reqLang = norm(post.getTargetLanguage());
        int count = 0;

        for (UserAccount u : userRepo.findByRoleInOrderByIdDesc(roles)) {
            if (u.isSuspended() || u.getEmail() == null) continue;
            if (u.getVerificationStatus() == VerificationStatus.REJECTED) continue;
            String email = normEmail(u.getEmail());
            TalentProfile tp = talentByEmail.get(email);
            ArtistProfile ap = artistByEmail.get(email);

            int followers = tp != null && tp.getFollowerCount() != null ? tp.getFollowerCount().intValue() : 0;
            BigDecimal engRate = tp != null && tp.getEngagementRate() != null ? tp.getEngagementRate() : BigDecimal.ZERO;
            int avgLikes = followers > 0 && engRate.compareTo(BigDecimal.ZERO) > 0
                    ? BigDecimal.valueOf(followers).multiply(engRate).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP).intValue()
                    : 0;
            int postsCount = 0; // conservative default when post telemetry is absent
            String langs = tp != null && StringUtils.hasText(tp.getLanguages())
                    ? tp.getLanguages()
                    : (ap != null ? safe(ap.getLanguages()) : "");

            if (followers < post.getMinFollowers()) continue;
            if (avgLikes < post.getMinAvgLikes()) continue;
            if (postsCount < post.getMinPosts()) continue;
            if (!reqLang.isEmpty()) {
                boolean langMatch = false;
                for (String token : reqLang.split("[,;/]+")) {
                    String tk = token.trim();
                    if (!tk.isEmpty() && norm(langs).contains(tk)) {
                        langMatch = true;
                        break;
                    }
                }
                if (!langMatch) continue;
            }

            if (matchRepo.findByPromotionPostIdAndProfessionalUserId(post.getId(), u.getId()).isPresent()) {
                continue;
            }

            AutoMatchRequest m = new AutoMatchRequest();
            m.setPromotionPostId(post.getId());
            m.setProfessionalUserId(u.getId());
            m.setProfessionalEmail(u.getEmail());
            m.setProfessionalRole(u.getRole().name());
            m.setFollowersSnapshot(followers);
            m.setAvgLikesSnapshot(avgLikes);
            m.setPostsSnapshot(postsCount);
            m.setStatus("MATCHED");
            m.setMatchedAt(LocalDateTime.now());
            matchRepo.save(m);
            count++;
        }
        return count;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPostsForPh(UserAccount phUser) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        return postRepo.findByProductionHouseIdOrderByIdDesc(ph.getId()).stream()
                .map(p -> toPostMap(p, appRepo.countByPromotionPostId(p.getId())))
                .toList();
    }

    @Transactional
    public Map<String, Object> updatePostStatus(UserAccount phUser, Long postId, String status) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        PromotionPost post = postRepo.findByIdAndProductionHouseId(postId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion post not found."));
        String s = safe(status).toUpperCase(Locale.ROOT);
        if (!Set.of("PUBLISHED", "PAUSED", "CLOSED").contains(s)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid status.");
        }
        post.setStatus(s);
        post.setUpdatedAt(LocalDateTime.now());
        post = postRepo.save(post);
        return toPostMap(post, appRepo.countByPromotionPostId(post.getId()));
    }

    // ==================== 2. PROFESSIONAL: PUBLISHED REQUESTS & APPLY ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPublishedRequestsForProfessional(UserAccount profUser) {
        requireProfessional(profUser);
        List<AutoMatchRequest> matches = matchRepo.findByProfessionalUserIdOrderByIdDesc(profUser.getId());
        List<Map<String, Object>> out = new ArrayList<>();
        for (AutoMatchRequest m : matches) {
            PromotionPost post = postRepo.findById(m.getPromotionPostId()).orElse(null);
            if (post == null || "CLOSED".equalsIgnoreCase(post.getStatus())) continue;
            Optional<PromotionApplication> existingApp = appRepo.findByPromotionPostIdAndProfessionalUserId(post.getId(), profUser.getId());
            Map<String, Object> row = toPostMap(post, 0);
            row.put("matchId", m.getId());
            row.put("matchStatus", m.getStatus());
            row.put("matchedAt", m.getMatchedAt() != null ? m.getMatchedAt().toString() : "");
            row.put("applied", existingApp.isPresent());
            row.put("applicationId", existingApp.map(PromotionApplication::getId).orElse(null));
            row.put("applicationStatus", existingApp.map(PromotionApplication::getStatus).orElse(null));
            out.add(row);
        }
        return out;
    }

    @Transactional
    public Map<String, Object> applyToPost(UserAccount profUser, Long postId, String pitchNote) {
        requireProfessional(profUser);
        PromotionPost post = postRepo.findById(postId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion post not found."));
        if (!"PUBLISHED".equalsIgnoreCase(post.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This promotion post is no longer accepting applications.");
        }
        AutoMatchRequest match = matchRepo.findByPromotionPostIdAndProfessionalUserId(postId, profUser.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not matched to this promotion post."));

        Optional<PromotionApplication> dup = appRepo.findByPromotionPostIdAndProfessionalUserId(postId, profUser.getId());
        if (dup.isPresent()) {
            return toApplicationMap(dup.get(), post, false);
        }

        String email = normEmail(profUser.getEmail());
        TalentProfile tp = talentRepo.findAll().stream()
                .filter(t -> email.equals(normEmail(t.getAccountEmail())))
                .findFirst().orElse(null);
        ArtistProfile ap = artistRepo.findAll().stream()
                .filter(a -> email.equals(normEmail(a.getEmail())))
                .findFirst().orElse(null);

        PromotionApplication app = new PromotionApplication();
        app.setPromotionPostId(post.getId());
        app.setAutoMatchRequestId(match.getId());
        app.setProductionHouseId(post.getProductionHouseId());
        app.setProfessionalUserId(profUser.getId());
        app.setProfessionalEmail(profUser.getEmail());
        app.setProfessionalName(profUser.getFullName() != null ? profUser.getFullName() : "Creator");
        app.setProfessionalRole(profUser.getRole().name());
        app.setProfessionalCity(tp != null && StringUtils.hasText(tp.getCity()) ? tp.getCity() : (ap != null ? safe(ap.getCity()) : safe(profUser.getCity())));
        app.setProfessionalPhotoUrl(tp != null && StringUtils.hasText(tp.getPhotoUrl())
                ? tp.getPhotoUrl()
                : (StringUtils.hasText(profUser.getProfilePhotoFileName()) ? "/uploads/" + profUser.getProfilePhotoFileName() : ""));
        app.setFollowersCount(match.getFollowersSnapshot());
        app.setAvgLikes(match.getAvgLikesSnapshot());
        app.setPostsCount(match.getPostsSnapshot());
        app.setLanguages(tp != null && StringUtils.hasText(tp.getLanguages()) ? tp.getLanguages() : (ap != null ? safe(ap.getLanguages()) : ""));
        app.setPitchNote(safe(pitchNote));
        app.setStatus("APPLIED");
        app.setCreatedAt(LocalDateTime.now());
        app.setUpdatedAt(LocalDateTime.now());
        app = appRepo.save(app);

        match.setStatus("APPLIED");
        matchRepo.save(match);

        return toApplicationMap(app, post, false);
    }

    // ==================== 3. PRODUCTION HOUSE: INCOMING REQUESTS & CONFIRM/DECLINE ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listIncomingApplicationsForPh(UserAccount phUser, Long postId) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        List<PromotionApplication> apps = postId != null
                ? appRepo.findByPromotionPostIdOrderByIdDesc(postId).stream()
                .filter(a -> Objects.equals(a.getProductionHouseId(), ph.getId())).toList()
                : appRepo.findByProductionHouseIdOrderByIdDesc(ph.getId());
        List<Map<String, Object>> out = new ArrayList<>();
        for (PromotionApplication a : apps) {
            PromotionPost post = postRepo.findById(a.getPromotionPostId()).orElse(null);
            out.add(toApplicationMap(a, post, true));
        }
        return out;
    }

    @Transactional
    public Map<String, Object> confirmApplication(UserAccount phUser, Long appId) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        PromotionApplication app = appRepo.findById(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if (!Objects.equals(app.getProductionHouseId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this application.");
        }
        app.setStatus("CONFIRMED");
        app.setConfirmedAt(LocalDateTime.now());
        app.setUpdatedAt(LocalDateTime.now());
        app = appRepo.save(app);

        PromotionPost post = postRepo.findById(app.getPromotionPostId()).orElse(null);
        ensureAgreementAndPayment(app, post);
        return toApplicationMap(app, post, true);
    }

    @Transactional
    public Map<String, Object> declineApplication(UserAccount phUser, Long appId) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        PromotionApplication app = appRepo.findById(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if (!Objects.equals(app.getProductionHouseId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this application.");
        }
        app.setStatus("DECLINED");
        app.setUpdatedAt(LocalDateTime.now());
        app = appRepo.save(app);
        PromotionPost post = postRepo.findById(app.getPromotionPostId()).orElse(null);
        return toApplicationMap(app, post, true);
    }

    // ==================== 4. CONFIRMED PROMOTIONS (AGREEMENT + RAZORPAY ESCROW) ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listConfirmedForPh(UserAccount phUser) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        List<PromotionApplication> list = appRepo.findByProductionHouseIdAndStatusOrderByIdDesc(ph.getId(), "CONFIRMED");
        return list.stream().map(a -> toApplicationMap(a, postRepo.findById(a.getPromotionPostId()).orElse(null), true)).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listConfirmedForProfessional(UserAccount profUser) {
        requireProfessional(profUser);
        List<PromotionApplication> list = appRepo.findByProfessionalUserIdAndStatusOrderByIdDesc(profUser.getId(), "CONFIRMED");
        return list.stream().map(a -> toApplicationMap(a, postRepo.findById(a.getPromotionPostId()).orElse(null), true)).toList();
    }

    @Transactional
    public Map<String, Object> signAgreement(UserAccount user, Long appId) {
        PromotionApplication app = appRepo.findById(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        boolean isPh = isPhOwner(user, app);
        boolean isProf = Objects.equals(user.getId(), app.getProfessionalUserId());
        if (!isPh && !isProf) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        if (!"CONFIRMED".equalsIgnoreCase(app.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Agreement is available only for confirmed promotions.");
        }
        PromotionPost post = postRepo.findById(app.getPromotionPostId()).orElse(null);
        PromotionAgreement agr = agrRepo.findByApplicationId(appId).orElseGet(() -> ensureAgreement(app, post));
        if (isPh) {
            ProductionHouse ph = phVerificationService.requireForUser(user);
            agr.setPhSigned(true);
            agr.setPhSignedByName(ph.getCompanyName() != null ? ph.getCompanyName() : user.getFullName());
            agr.setPhSignedAt(LocalDateTime.now());
        } else {
            agr.setProfessionalSigned(true);
            agr.setProfessionalSignedByName(user.getFullName() != null ? user.getFullName() : app.getProfessionalName());
            agr.setProfessionalSignedAt(LocalDateTime.now());
        }
        agr.setStatus(agr.isPhSigned() && agr.isProfessionalSigned() ? "SIGNED" : "PARTIALLY_SIGNED");
        agr.setUpdatedAt(LocalDateTime.now());
        agr = agrRepo.save(agr);
        return toAgreementMap(agr);
    }

    @Transactional
    public Map<String, Object> lockAgreedFee(UserAccount phUser, Long appId, BigDecimal amountInr) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        PromotionApplication app = appRepo.findById(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if (!Objects.equals(app.getProductionHouseId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        }
        if (amountInr == null || amountInr.compareTo(BigDecimal.ONE) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Agreed fee must be at least ₹1.");
        }
        PromotionPost post = postRepo.findById(app.getPromotionPostId()).orElse(null);
        PromotionPayment pay = payRepo.findByApplicationId(appId).orElseGet(() -> ensurePayment(app, post));
        if (Set.of("FUNDED_ESCROW", "RELEASED_PAID").contains(pay.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment is already funded and cannot be changed.");
        }
        BigDecimal scaled = amountInr.setScale(2, RoundingMode.HALF_UP);
        pay.setAgreedAmountInr(scaled);
        pay.setAmountInPaise(scaled.multiply(BigDecimal.valueOf(100)).longValueExact());
        pay.setStatus("AGREED");
        pay.setUpdatedAt(LocalDateTime.now());
        pay = payRepo.save(pay);
        return toPaymentMap(pay);
    }

    @Transactional
    public Map<String, Object> createRazorpayOrder(UserAccount phUser, Long appId) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        PromotionApplication app = appRepo.findById(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if (!Objects.equals(app.getProductionHouseId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        }
        PromotionAgreement agr = agrRepo.findByApplicationId(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Agreement not ready."));
        if (!"SIGNED".equalsIgnoreCase(agr.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Both parties must sign the Agreement before funding via Razorpay.");
        }
        PromotionPayment pay = payRepo.findByApplicationId(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment record not found."));
        if (pay.getAmountInPaise() <= 0 || !"AGREED".equalsIgnoreCase(pay.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please lock the agreed promotion fee before paying.");
        }

        String keyId = resolveRazorpayKeyId();
        String keySecret = resolveRazorpayKeySecret();
        if (!StringUtils.hasText(keyId) || !StringUtils.hasText(keySecret)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Razorpay credentials are not configured on the server.");
        }

        String receipt = "promo_" + appId + "_" + System.currentTimeMillis();
        Map<String, String> notes = Map.of(
                "module", "AUTO_MATCH_PROMO",
                "applicationId", String.valueOf(appId),
                "promotionPostId", String.valueOf(app.getPromotionPostId())
        );

        RazorpayGatewayClient.RazorpayOrderResult order = gatewayClient.createOrder(
                keyId, keySecret, pay.getAmountInPaise(), "INR", receipt, notes
        );

        pay.setReceipt(receipt);
        pay.setRazorpayOrderId(order.orderId());
        pay.setUpdatedAt(LocalDateTime.now());
        payRepo.save(pay);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("orderId", order.orderId());
        resp.put("keyId", keyId);
        resp.put("amountInPaise", order.amountPaise());
        resp.put("amountInr", pay.getAgreedAmountInr());
        resp.put("currency", "INR");
        resp.put("receipt", receipt);
        resp.put("applicationId", appId);
        return resp;
    }

    @Transactional
    public Map<String, Object> verifyRazorpayPayment(UserAccount phUser, Long appId, Map<String, Object> body) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        PromotionApplication app = appRepo.findById(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if (!Objects.equals(app.getProductionHouseId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        }
        PromotionPayment pay = payRepo.findByApplicationId(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment record not found."));

        String orderId = safe(body.get("razorpay_order_id"));
        String paymentId = safe(body.get("razorpay_payment_id"));
        String signature = safe(body.get("razorpay_signature"));
        if (!StringUtils.hasText(orderId) || !StringUtils.hasText(paymentId) || !StringUtils.hasText(signature)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing Razorpay verification fields.");
        }
        if (StringUtils.hasText(pay.getRazorpayOrderId()) && !pay.getRazorpayOrderId().equals(orderId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Razorpay order ID mismatch.");
        }
        String keySecret = resolveRazorpayKeySecret();
        if (!verifyHmac(orderId + "|" + paymentId, signature, keySecret)) {
            pay.setStatus("FAILED");
            pay.setUpdatedAt(LocalDateTime.now());
            payRepo.save(pay);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Razorpay signature.");
        }

        pay.setRazorpayOrderId(orderId);
        pay.setRazorpayPaymentId(paymentId);
        pay.setRazorpaySignature(signature);
        pay.setStatus("FUNDED_ESCROW");
        pay.setFundedAt(LocalDateTime.now());
        pay.setUpdatedAt(LocalDateTime.now());
        pay = payRepo.save(pay);
        return toPaymentMap(pay);
    }

    @Transactional
    public Map<String, Object> submitProofLink(UserAccount profUser, Long appId, String proofUrl) {
        requireProfessional(profUser);
        PromotionApplication app = appRepo.findById(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if (!Objects.equals(app.getProfessionalUserId(), profUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        }
        if (!StringUtils.hasText(proofUrl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a live Reel or Post URL.");
        }
        PromotionPayment pay = payRepo.findByApplicationId(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment record not found."));
        pay.setProofUrl(proofUrl.trim());
        pay.setProofSubmittedAt(LocalDateTime.now());
        pay.setUpdatedAt(LocalDateTime.now());
        pay = payRepo.save(pay);
        return toPaymentMap(pay);
    }

    @Transactional
    public Map<String, Object> approveAndReleasePayout(UserAccount phUser, Long appId) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        PromotionApplication app = appRepo.findById(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if (!Objects.equals(app.getProductionHouseId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        }
        PromotionPayment pay = payRepo.findByApplicationId(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment record not found."));
        if (!"FUNDED_ESCROW".equalsIgnoreCase(pay.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Funds must be in Escrow before releasing payout.");
        }
        pay.setStatus("RELEASED_PAID");
        pay.setReleasedAt(LocalDateTime.now());
        pay.setUpdatedAt(LocalDateTime.now());
        pay = payRepo.save(pay);
        return toPaymentMap(pay);
    }

    // ==================== 5. DISCUSSION & DEAL TALK MESSAGES ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listMessages(UserAccount user, Long appId, String threadType) {
        PromotionApplication app = appRepo.findById(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if (!isPhOwner(user, app) && !Objects.equals(user.getId(), app.getProfessionalUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        }
        String tt = "DEAL_TALK".equalsIgnoreCase(threadType) ? "DEAL_TALK" : "DISCUSSION";
        return msgRepo.findByApplicationIdAndThreadTypeOrderByIdAsc(appId, tt).stream()
                .map(m -> {
                    Map<String, Object> r = new LinkedHashMap<>();
                    r.put("id", m.getId());
                    r.put("threadType", m.getThreadType());
                    r.put("senderRole", m.getSenderRole());
                    r.put("senderName", m.getSenderName());
                    r.put("body", m.getBody());
                    r.put("sentAt", m.getSentAt() != null ? m.getSentAt().toString() : "");
                    return r;
                }).toList();
    }

    @Transactional
    public Map<String, Object> sendMessage(UserAccount user, Long appId, String threadType, String body) {
        PromotionApplication app = appRepo.findById(appId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        boolean isPh = isPhOwner(user, app);
        boolean isProf = Objects.equals(user.getId(), app.getProfessionalUserId());
        if (!isPh && !isProf) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        if (!StringUtils.hasText(body)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message cannot be empty.");
        }
        String tt = "DEAL_TALK".equalsIgnoreCase(threadType) ? "DEAL_TALK" : "DISCUSSION";
        PromotionMessage msg = new PromotionMessage();
        msg.setApplicationId(appId);
        msg.setThreadType(tt);
        msg.setSenderRole(isPh ? "PRODUCTION_HOUSE" : "PROFESSIONAL");
        msg.setSenderUserId(user.getId());
        if (isPh) {
            ProductionHouse ph = phVerificationService.requireForUser(user);
            msg.setSenderName(ph.getCompanyName() != null ? ph.getCompanyName() : user.getFullName());
        } else {
            msg.setSenderName(user.getFullName() != null ? user.getFullName() : app.getProfessionalName());
        }
        msg.setBody(body.trim());
        msg.setSentAt(LocalDateTime.now());
        msg = msgRepo.save(msg);

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", msg.getId());
        r.put("threadType", msg.getThreadType());
        r.put("senderRole", msg.getSenderRole());
        r.put("senderName", msg.getSenderName());
        r.put("body", msg.getBody());
        r.put("sentAt", msg.getSentAt().toString());
        return r;
    }

    // ==================== 6. RAZORPAY WEBHOOK HANDLER ====================

    @Transactional
    public Map<String, Object> handleWebhook(String rawBody, String signatureHeader, String eventIdHeader) {
        String webhookSecret = resolveWebhookSecret();
        if (!StringUtils.hasText(webhookSecret)) {
            return Map.of("ok", false, "reason", "RAZORPAY_WEBHOOK_SECRET not configured");
        }
        if (!verifyHmac(rawBody, safe(signatureHeader), webhookSecret)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid X-Razorpay-Signature header.");
        }
        String eventKey = StringUtils.hasText(eventIdHeader)
                ? eventIdHeader.trim()
                : "rzp_promo_" + Integer.toHexString(rawBody.hashCode());
        if (webhookLogRepo.findByEventKey(eventKey).isPresent()) {
            return Map.of("ok", true, "status", "DUPLICATE_IGNORED", "eventId", eventKey);
        }

        String eventName = "";
        String orderId = null;
        String paymentId = null;
        try {
            Map<String, Object> json = objectMapper.readValue(rawBody, MAP_TYPE);
            eventName = safe(json.get("event"));
            Map<String, Object> payload = castMap(json.get("payload"));
            Map<String, Object> payWrap = castMap(payload.get("payment"));
            Map<String, Object> payEntity = castMap(payWrap.get("entity"));
            Map<String, Object> ordWrap = castMap(payload.get("order"));
            Map<String, Object> ordEntity = castMap(ordWrap.get("entity"));
            orderId = firstNonBlank(safe(payEntity.get("order_id")), safe(ordEntity.get("id")));
            paymentId = safe(payEntity.get("id"));

            if (StringUtils.hasText(orderId)) {
                PromotionPayment pp = payRepo.findByRazorpayOrderId(orderId).orElse(null);
                if (pp != null) {
                    if ("order.paid".equals(eventName) || "payment.captured".equals(eventName)) {
                        if (!"RELEASED_PAID".equalsIgnoreCase(pp.getStatus())) {
                            pp.setStatus("FUNDED_ESCROW");
                            if (pp.getFundedAt() == null) pp.setFundedAt(LocalDateTime.now());
                        }
                        if (StringUtils.hasText(paymentId)) pp.setRazorpayPaymentId(paymentId);
                        pp.setUpdatedAt(LocalDateTime.now());
                        payRepo.save(pp);
                    } else if ("payment.failed".equals(eventName)) {
                        if ("AGREED".equalsIgnoreCase(pp.getStatus()) || "NEGOTIATING".equalsIgnoreCase(pp.getStatus())) {
                            pp.setStatus("FAILED");
                            pp.setUpdatedAt(LocalDateTime.now());
                            payRepo.save(pp);
                        }
                    }
                }
            }
        } catch (Exception ex) {
            RazorpayWebhookLog log = new RazorpayWebhookLog();
            log.setEventKey(eventKey);
            log.setEventName(eventName.isEmpty() ? "unknown" : eventName);
            log.setVerifiedSignature(true);
            log.setProcessingStatus("FAILED");
            log.setProcessingNote(ex.getMessage());
            log.setPayloadJson(rawBody);
            webhookLogRepo.save(log);
            return Map.of("ok", false, "status", "FAILED", "error", safe(ex.getMessage()));
        }

        RazorpayWebhookLog log = new RazorpayWebhookLog();
        log.setEventKey(eventKey);
        log.setEventName(eventName.isEmpty() ? "unknown" : eventName);
        log.setRazorpayOrderId(orderId);
        log.setRazorpayPaymentId(paymentId);
        log.setVerifiedSignature(true);
        log.setProcessingStatus("PROCESSED");
        log.setPayloadJson(rawBody);
        webhookLogRepo.save(log);

        return Map.of("ok", true, "status", "PROCESSED", "event", eventName);
    }

    // ==================== HELPERS ====================

    private void ensureAgreementAndPayment(PromotionApplication app, PromotionPost post) {
        ensureAgreement(app, post);
        ensurePayment(app, post);
    }

    private PromotionAgreement ensureAgreement(PromotionApplication app, PromotionPost post) {
        return agrRepo.findByApplicationId(app.getId()).orElseGet(() -> {
            PromotionAgreement agr = new PromotionAgreement();
            agr.setApplicationId(app.getId());
            agr.setPromotionPostId(app.getPromotionPostId());
            agr.setPromotionStage(post != null ? post.getPromotionStage() : "");
            agr.setEventDate(post != null ? post.getEventDate() : "");
            agr.setEventTime(post != null ? post.getEventTime() : "");
            agr.setVenue(post != null ? post.getVenue() : "");
            agr.setDeliverables(post != null ? post.getDescription() : "");
            agr.setSummaryText("Digital Promotion Agreement between "
                    + (post != null ? post.getProductionHouseName() : "Production House")
                    + " and " + app.getProfessionalName()
                    + " for movie \"" + (post != null ? post.getMovieTitle() : "") + "\" ("
                    + (post != null ? post.getPromotionStage() : "") + ").");
            agr.setStatus("PENDING");
            agr.setCreatedAt(LocalDateTime.now());
            agr.setUpdatedAt(LocalDateTime.now());
            return agrRepo.save(agr);
        });
    }

    private PromotionPayment ensurePayment(PromotionApplication app, PromotionPost post) {
        return payRepo.findByApplicationId(app.getId()).orElseGet(() -> {
            PromotionPayment p = new PromotionPayment();
            p.setApplicationId(app.getId());
            p.setPromotionPostId(app.getPromotionPostId());
            p.setProductionHouseId(app.getProductionHouseId());
            p.setProfessionalUserId(app.getProfessionalUserId());
            p.setAgreedAmountInr(BigDecimal.ZERO);
            p.setAmountInPaise(0L);
            p.setCurrency("INR");
            p.setStatus("NEGOTIATING");
            p.setCreatedAt(LocalDateTime.now());
            p.setUpdatedAt(LocalDateTime.now());
            return payRepo.save(p);
        });
    }

    private boolean isPhOwner(UserAccount user, PromotionApplication app) {
        if (user == null) return false;
        try {
            ProductionHouse ph = phVerificationService.requireForUser(user);
            return Objects.equals(ph.getId(), app.getProductionHouseId());
        } catch (Exception ignored) {
            return false;
        }
    }

    private void requireProfessional(UserAccount user) {
        if (user == null || (user.getRole() != UserRole.ACTOR && user.getRole() != UserRole.INFLUENCER)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Actor or Influencer account required.");
        }
    }

    private String storeFile(MultipartFile file, String subdir) {
        try {
            Path dir = Paths.get(uploadDir, subdir);
            Files.createDirectories(dir);
            String orig = file.getOriginalFilename() != null ? file.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_") : "file";
            String name = System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 6) + "_" + orig;
            Path dest = dir.resolve(name);
            Files.copy(file.getInputStream(), dest, StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/" + subdir + "/" + name;
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store uploaded file.");
        }
    }

    private String resolveRazorpayKeyId() {
        String v = System.getenv("RAZORPAY_KEY_ID");
        if (StringUtils.hasText(v)) return v.trim();
        return safe(env.getProperty("razorpay.key.id", ""));
    }

    private String resolveRazorpayKeySecret() {
        String v = System.getenv("RAZORPAY_KEY_SECRET");
        if (StringUtils.hasText(v)) return v.trim();
        return safe(env.getProperty("razorpay.key.secret", ""));
    }

    private String resolveWebhookSecret() {
        String v = System.getenv("RAZORPAY_WEBHOOK_SECRET");
        if (StringUtils.hasText(v)) return v.trim();
        return safe(env.getProperty("razorpay.webhook.secret", ""));
    }

    private boolean verifyHmac(String data, String expectedHex, String secret) {
        if (!StringUtils.hasText(expectedHex) || !StringUtils.hasText(secret)) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return MessageDigest.isEqual(
                    sb.toString().getBytes(StandardCharsets.UTF_8),
                    expectedHex.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception ex) {
            return false;
        }
    }

    private Map<String, Object> toPostMap(PromotionPost p, long appsCount) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("postCode", p.getPostCode());
        m.put("productionHouseId", p.getProductionHouseId());
        m.put("productionHouseName", p.getProductionHouseName());
        m.put("movieTitle", p.getMovieTitle());
        m.put("promotionStage", p.getPromotionStage());
        m.put("posterUrl", safe(p.getPosterUrl()));
        m.put("eventPhotos", parseList(p.getEventPhotosJson()));
        m.put("eventDate", safe(p.getEventDate()));
        m.put("eventTime", safe(p.getEventTime()));
        m.put("venue", safe(p.getVenue()));
        m.put("description", safe(p.getDescription()));
        m.put("minFollowers", p.getMinFollowers());
        m.put("minAvgLikes", p.getMinAvgLikes());
        m.put("minPosts", p.getMinPosts());
        m.put("targetLanguage", safe(p.getTargetLanguage()));
        m.put("targetRole", p.getTargetRole());
        m.put("status", p.getStatus());
        m.put("matchedCount", p.getMatchedCount());
        m.put("applicationsCount", appsCount);
        m.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : "");
        return m;
    }

    private Map<String, Object> toApplicationMap(PromotionApplication a, PromotionPost post, boolean includeDetails) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("promotionPostId", a.getPromotionPostId());
        m.put("productionHouseId", a.getProductionHouseId());
        m.put("productionHouseName", post != null ? post.getProductionHouseName() : "");
        m.put("movieTitle", post != null ? post.getMovieTitle() : "");
        m.put("promotionStage", post != null ? post.getPromotionStage() : "");
        m.put("posterUrl", post != null ? safe(post.getPosterUrl()) : "");
        m.put("eventDate", post != null ? safe(post.getEventDate()) : "");
        m.put("eventTime", post != null ? safe(post.getEventTime()) : "");
        m.put("venue", post != null ? safe(post.getVenue()) : "");
        m.put("deliverables", post != null ? safe(post.getDescription()) : "");
        m.put("professionalUserId", a.getProfessionalUserId());
        m.put("professionalName", a.getProfessionalName());
        m.put("professionalRole", a.getProfessionalRole());
        m.put("professionalCity", safe(a.getProfessionalCity()));
        m.put("professionalPhotoUrl", safe(a.getProfessionalPhotoUrl()));
        m.put("followersCount", a.getFollowersCount());
        m.put("avgLikes", a.getAvgLikes());
        m.put("postsCount", a.getPostsCount());
        m.put("languages", safe(a.getLanguages()));
        m.put("pitchNote", safe(a.getPitchNote()));
        m.put("status", a.getStatus());
        m.put("confirmedAt", a.getConfirmedAt() != null ? a.getConfirmedAt().toString() : "");
        m.put("createdAt", a.getCreatedAt() != null ? a.getCreatedAt().toString() : "");
        if (includeDetails) {
            m.put("agreement", agrRepo.findByApplicationId(a.getId()).map(this::toAgreementMap).orElse(null));
            m.put("payment", payRepo.findByApplicationId(a.getId()).map(this::toPaymentMap).orElse(null));
        }
        return m;
    }

    private Map<String, Object> toAgreementMap(PromotionAgreement agr) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", agr.getId());
        m.put("applicationId", agr.getApplicationId());
        m.put("summaryText", safe(agr.getSummaryText()));
        m.put("deliverables", safe(agr.getDeliverables()));
        m.put("promotionStage", safe(agr.getPromotionStage()));
        m.put("eventDate", safe(agr.getEventDate()));
        m.put("eventTime", safe(agr.getEventTime()));
        m.put("venue", safe(agr.getVenue()));
        m.put("phSigned", agr.isPhSigned());
        m.put("phSignedByName", safe(agr.getPhSignedByName()));
        m.put("phSignedAt", agr.getPhSignedAt() != null ? agr.getPhSignedAt().toString() : "");
        m.put("professionalSigned", agr.isProfessionalSigned());
        m.put("professionalSignedByName", safe(agr.getProfessionalSignedByName()));
        m.put("professionalSignedAt", agr.getProfessionalSignedAt() != null ? agr.getProfessionalSignedAt().toString() : "");
        m.put("status", agr.getStatus());
        return m;
    }

    private Map<String, Object> toPaymentMap(PromotionPayment p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("applicationId", p.getApplicationId());
        m.put("agreedAmountInr", p.getAgreedAmountInr() != null ? p.getAgreedAmountInr() : BigDecimal.ZERO);
        m.put("amountInPaise", p.getAmountInPaise());
        m.put("currency", p.getCurrency());
        m.put("status", p.getStatus());
        m.put("receipt", safe(p.getReceipt()));
        m.put("razorpayOrderId", safe(p.getRazorpayOrderId()));
        m.put("razorpayPaymentId", safe(p.getRazorpayPaymentId()));
        m.put("razorpayTransferId", safe(p.getRazorpayTransferId()));
        m.put("proofUrl", safe(p.getProofUrl()));
        m.put("proofSubmittedAt", p.getProofSubmittedAt() != null ? p.getProofSubmittedAt().toString() : "");
        m.put("fundedAt", p.getFundedAt() != null ? p.getFundedAt().toString() : "");
        m.put("releasedAt", p.getReleasedAt() != null ? p.getReleasedAt().toString() : "");
        return m;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> castMap(Object o) {
        return o instanceof Map<?, ?> ? (Map<String, Object>) o : Map.of();
    }

    private List<String> parseList(String json) {
        if (!StringUtils.hasText(json)) return List.of();
        try { return objectMapper.readValue(json, LIST_TYPE); } catch (Exception e) { return List.of(); }
    }

    private String toJson(Object obj) {
        try { return objectMapper.writeValueAsString(obj); } catch (Exception e) { return "[]"; }
    }

    private String safe(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    private String norm(String s) { return safe(s).toLowerCase(Locale.ROOT); }
    private String normEmail(String s) { return safe(s).toLowerCase(Locale.ROOT); }
    private String firstNonBlank(String a, String b) { return StringUtils.hasText(a) ? a : b; }
}
