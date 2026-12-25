package com.example.demo.controller;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/platform")
public class PlatformSocialController {

    private final SessionAuthService sessionAuthService;
    private final UserAccountRepository userAccountRepository;
    private final SavedWishlistItemRepository wishlistRepository;
    private final UserFollowRepository followRepository;
    private final UserLikeRepository likeRepository;
    private final NetworkConnectionRepository networkConnectionRepository;
    private final ProfessionalVideoRepository videoRepository;
    private final UserSubscriptionRepository subscriptionRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final VendorNotificationRepository notificationRepository;

    @Autowired(required = false)
    private com.talentplatform.brand.repository.ChatMessageRepository brandChatRepository;

    @Autowired(required = false)
    private com.talentplatform.brand.repository.BrandProfileRepository brandProfileRepository;

    @Autowired(required = false)
    private com.talentplatform.brand.repository.TalentProfileRepository talentProfileRepository;

    @Autowired(required = false)
    private ProfessionalAvailabilityRepository availabilityRepository;

    @Autowired(required = false)
    private in.sp.main.repository.ArtistProfileRepository artistProfileRepository;

    @Autowired(required = false)
    private CategoryVendorBookingRepository categoryVendorBookingRepository;

    @Autowired(required = false)
    private in.sp.main.repository.CastingCompanyRepository castingCompanyRepository;

    @Autowired(required = false)
    private InfluencerPromotionRequestRepository promoRequestRepository;

    @Autowired(required = false)
    private com.example.demo.service.ProfessionalPlanGuardService planGuardService;

    @Autowired(required = false)
    private InvestorProfileRepository investorProfileRepository;

    @Autowired(required = false)
    private in.sp.main.service.SessionAuthHelper sessionAuthHelper;

    @Autowired(required = false)
    private com.example.demo.service.SharedPlatformService sharedPlatformService;

    @Autowired(required = false)
    private com.talentplatform.brand.repository.BrandFollowRepository brandFollowRepository;

    public PlatformSocialController(
            SessionAuthService sessionAuthService,
            UserAccountRepository userAccountRepository,
            SavedWishlistItemRepository wishlistRepository,
            UserFollowRepository followRepository,
            UserLikeRepository likeRepository,
            NetworkConnectionRepository networkConnectionRepository,
            ProfessionalVideoRepository videoRepository,
            UserSubscriptionRepository subscriptionRepository,
            ChatMessageRepository chatMessageRepository,
            SupportTicketRepository supportTicketRepository,
            VendorNotificationRepository notificationRepository
    ) {
        this.sessionAuthService = sessionAuthService;
        this.userAccountRepository = userAccountRepository;
        this.wishlistRepository = wishlistRepository;
        this.followRepository = followRepository;
        this.likeRepository = likeRepository;
        this.networkConnectionRepository = networkConnectionRepository;
        this.videoRepository = videoRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.supportTicketRepository = supportTicketRepository;
        this.notificationRepository = notificationRepository;
    }

    // ==================== WISHLIST / SAVED ====================

    @GetMapping("/wishlist")
    public List<SavedWishlistItem> listWishlist(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request);
        return wishlistRepository.findByUserOrderByCreatedAtDesc(user);
    }

    @PostMapping("/wishlist")
    public SavedWishlistItem saveToWishlist(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request);
        String itemType = String.valueOf(body.getOrDefault("itemType", "SERVICE"));
        Long targetId = Long.valueOf(String.valueOf(body.get("targetId")));
        if (wishlistRepository.existsByUserAndItemTypeAndTargetId(user, itemType, targetId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Already saved in your wishlist.");
        }
        if (planGuardService != null && (user.getRole() == UserRole.ACTOR || user.getRole() == UserRole.INFLUENCER)) {
            planGuardService.requireWishlistSlot(user);
        }
        SavedWishlistItem item = new SavedWishlistItem();
        item.setUser(user);
        item.setItemType(itemType);
        item.setTargetId(targetId);
        item.setTitle(String.valueOf(body.getOrDefault("title", "Saved Item")));
        item.setSubtitle(body.get("subtitle") == null ? null : String.valueOf(body.get("subtitle")));
        item.setCreatedAt(LocalDateTime.now());
        return wishlistRepository.save(item);
    }

    @DeleteMapping("/wishlist/{id}")
    public Map<String, Boolean> removeWishlist(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request);
        SavedWishlistItem item = wishlistRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Saved item not found."));
        if (!item.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        wishlistRepository.delete(item);
        return Map.of("deleted", true);
    }

    // ==================== FOLLOWERS & FOLLOWING ====================

    @GetMapping("/directory")
    public List<Map<String, Object>> directory(HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        boolean activePass = hasPassForPlatformUser(me);
        DirectoryLookupContext ctx = buildLookupContext(me);
        return userAccountRepository.findAll().stream()
                .filter(u -> !u.getId().equals(me.getId()))
                .filter(u -> u.getRole() != UserRole.ADMIN && !u.isSuspended())
                .filter(u -> u.getVerificationStatus() == VerificationStatus.APPROVED)
                .filter(UserAccount::isPublicProfile)
                .map(u -> {
                    Map<String, Object> m = toMemberSummary(me, u, ctx);
                    return activePass ? m : redactSocialMemberMap(m);
                })
                .toList();
    }

    private static final class DirectoryLookupContext {
        final Map<Long, Long> followerCounts = new HashMap<>();
        final Set<Long> myFollowingIds = new HashSet<>();
        final Map<Long, Long> likeCounts = new HashMap<>();
        final Set<Long> myLikedIds = new HashSet<>();
        final Map<Long, String> planTierByUserId = new HashMap<>();
        final Map<Long, List<ProfessionalVideo>> videosByUserId = new HashMap<>();
        final Map<Long, List<Map<String, Object>>> moviePromosByUserId = new HashMap<>();
        final Map<Long, List<ProfessionalAvailability>> availByUserId = new HashMap<>();
        final Map<Long, NetworkConnection> activeConnByOtherId = new HashMap<>();
    }

    private DirectoryLookupContext buildLookupContext(UserAccount me) {
        DirectoryLookupContext ctx = new DirectoryLookupContext();
        Long myId = me.getId();
        for (UserFollow f : followRepository.findAll()) {
            if (f.getFollowing() != null) {
                Long targetId = f.getFollowing().getId();
                ctx.followerCounts.merge(targetId, 1L, Long::sum);
                if (f.getFollower() != null && myId.equals(f.getFollower().getId())) {
                    ctx.myFollowingIds.add(targetId);
                }
            }
        }
        for (UserLike l : likeRepository.findAll()) {
            if (l.getLikedUser() != null) {
                Long targetId = l.getLikedUser().getId();
                ctx.likeCounts.merge(targetId, 1L, Long::sum);
                if (l.getLiker() != null && myId.equals(l.getLiker().getId())) {
                    ctx.myLikedIds.add(targetId);
                }
            }
        }
        Map<Long, Long> bestSubId = new HashMap<>();
        for (UserSubscription s : subscriptionRepository.findAll()) {
            if (s.getUser() != null && "ACTIVE".equalsIgnoreCase(s.getStatus())) {
                Long uid = s.getUser().getId();
                Long prevId = bestSubId.get(uid);
                if (prevId == null || (s.getId() != null && s.getId() > prevId)) {
                    bestSubId.put(uid, s.getId());
                    ctx.planTierByUserId.put(uid, s.getPlan() != null ? s.getPlan().getTier() : "FREE");
                }
            }
        }
        for (ProfessionalVideo v : videoRepository.findAll()) {
            if (v.getUser() != null) {
                ctx.videosByUserId.computeIfAbsent(v.getUser().getId(), k -> new ArrayList<>()).add(v);
            }
        }
        ctx.videosByUserId.values().forEach(list -> list.sort(
                Comparator.comparing(ProfessionalVideo::getUploadedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(ProfessionalVideo::getId, Comparator.nullsLast(Comparator.reverseOrder()))
        ));
        if (promoRequestRepository != null) {
            for (InfluencerPromotionRequest req : promoRequestRepository.findAll()) {
                if (req.getInfluencerId() == null) continue;
                String st = req.getStatus() == null ? "" : req.getStatus().trim().toUpperCase(Locale.ROOT);
                if (!("APPROVED_LIVE".equals(st) || "COMPLETED".equals(st) || "DRAFT_SUBMITTED".equals(st))) continue;
                String mediaUrl = req.getLivePostUrl() != null && !req.getLivePostUrl().isBlank()
                        ? req.getLivePostUrl().trim()
                        : (req.getDraftUrl() != null ? req.getDraftUrl().trim() : "");
                if (mediaUrl.isBlank()) continue;
                Map<String, Object> mp = new LinkedHashMap<>();
                mp.put("id", "mp-" + req.getId());
                mp.put("title", (req.getMovieTitle() != null && !req.getMovieTitle().isBlank() ? req.getMovieTitle() : "Movie Promotion")
                        + (req.getDeliverables() != null && !req.getDeliverables().isBlank() ? " — " + req.getDeliverables() : ""));
                mp.put("category", req.getDeliverables() != null && !req.getDeliverables().isBlank() ? req.getDeliverables() : "Movie Promotion");
                mp.put("videoType", "MOVIE_PROMO");
                mp.put("movieTitle", req.getMovieTitle() == null ? "" : req.getMovieTitle());
                mp.put("companyName", "");
                mp.put("description", req.getCustomBrief() == null ? "" : req.getCustomBrief());
                mp.put("videoUrl", mediaUrl);
                mp.put("durationLabel", st.replace('_', ' '));
                mp.put("uploadedAt", req.getUpdatedAt() != null ? req.getUpdatedAt().toString() : "");
                ctx.moviePromosByUserId.computeIfAbsent(req.getInfluencerId(), k -> new ArrayList<>()).add(mp);
            }
        }
        if (availabilityRepository != null) {
            for (ProfessionalAvailability av : availabilityRepository.findAll()) {
                if (av.getUser() != null) {
                    ctx.availByUserId.computeIfAbsent(av.getUser().getId(), k -> new ArrayList<>()).add(av);
                }
            }
            ctx.availByUserId.values().forEach(list -> list.sort(
                    Comparator.comparing(ProfessionalAvailability::getAvailableDate, Comparator.nullsLast(Comparator.naturalOrder()))
            ));
        }
        for (NetworkConnection nc : networkConnectionRepository.findAll()) {
            if (nc.getRequester() == null || nc.getRecipient() == null) continue;
            Long reqId = nc.getRequester().getId();
            Long recId = nc.getRecipient().getId();
            Long otherId = myId.equals(reqId) ? recId : (myId.equals(recId) ? reqId : null);
            if (otherId == null) continue;
            String st = nc.getStatus();
            if ("ACCEPTED".equalsIgnoreCase(st)) {
                ctx.activeConnByOtherId.put(otherId, nc);
            } else if ("PENDING".equalsIgnoreCase(st)) {
                NetworkConnection existing = ctx.activeConnByOtherId.get(otherId);
                if (existing == null || !"ACCEPTED".equalsIgnoreCase(existing.getStatus())) {
                    ctx.activeConnByOtherId.put(otherId, nc);
                }
            }
        }
        return ctx;
    }

    private Map<String, Object> toMemberSummary(UserAccount me, UserAccount u, DirectoryLookupContext ctx) {
        Map<String, Object> m = new LinkedHashMap<>();
        Long uid = u.getId();
        m.put("id", uid);
        m.put("fullName", u.getFullName());
        m.put("organizationName", u.getOrganizationName() == null ? "" : u.getOrganizationName());
        m.put("role", u.getRole().name());
        m.put("roleDisplayName", u.getRole().getDisplayName());
        m.put("professionalCategory", u.getProfessionalCategory() == null ? "" : u.getProfessionalCategory());
        m.put("city", u.getCity() == null ? "" : u.getCity());
        m.put("bio", u.getPortfolioOrBio() == null ? "" : u.getPortfolioOrBio());
        m.put("profilePhotoUrl", com.example.demo.service.PortalBridgeService.buildPhotoUrl(u.getProfilePhotoFileName()));
        m.put("verified", u.getVerificationStatus() == VerificationStatus.APPROVED);
        m.put("followersCount", ctx.followerCounts.getOrDefault(uid, 0L));
        m.put("following", ctx.myFollowingIds.contains(uid));
        m.put("likesCount", ctx.likeCounts.getOrDefault(uid, 0L));
        m.put("liked", ctx.myLikedIds.contains(uid));
        m.put("planTier", ctx.planTierByUserId.getOrDefault(uid, "FREE"));
        List<Map<String, Object>> reels = new ArrayList<>(ctx.videosByUserId.getOrDefault(uid, List.of()).stream()
                .map(v -> {
                    Map<String, Object> vm = new LinkedHashMap<>();
                    vm.put("id", v.getId());
                    vm.put("title", v.getTitle() == null ? "Showreel" : v.getTitle());
                    vm.put("category", v.getCategory() == null ? "Showreel" : v.getCategory());
                    vm.put("videoType", v.getVideoType() == null || v.getVideoType().isBlank() ? "PORTFOLIO" : v.getVideoType());
                    vm.put("companyName", v.getCompanyName() == null ? "" : v.getCompanyName());
                    vm.put("description", v.getDescription() == null ? "" : v.getDescription());
                    vm.put("videoUrl", v.getVideoUrl() == null ? "" : v.getVideoUrl());
                    vm.put("durationLabel", v.getDurationLabel() == null ? "" : v.getDurationLabel());
                    vm.put("uploadedAt", v.getUploadedAt() == null ? "" : v.getUploadedAt().toString());
                    return vm;
                })
                .toList());
        List<Map<String, Object>> moviePromos = ctx.moviePromosByUserId.getOrDefault(uid, List.of());
        reels.addAll(moviePromos);
        m.put("videos", reels);
        m.put("moviePromotions", moviePromos);
        m.put("videosCount", reels.size());
        m.put("availabilityLabel", u.getAvailabilityLabel());
        List<Map<String, Object>> calDates = ctx.availByUserId.getOrDefault(uid, List.of()).stream()
                .map(av -> Map.<String, Object>of(
                        "date", av.getAvailableDate().toString(),
                        "status", av.getStatus() == null ? "AVAILABLE" : av.getStatus(),
                        "note", av.getNote() == null ? "" : av.getNote()
                ))
                .toList();
        m.put("availabilityDates", calDates);

        NetworkConnection activeConn = ctx.activeConnByOtherId.get(uid);
        if (activeConn == null) {
            m.put("connectionStatus", "NONE");
            m.put("connectionRequestId", null);
            m.put("canChat", false);
        } else if ("ACCEPTED".equalsIgnoreCase(activeConn.getStatus())) {
            m.put("connectionStatus", "ACCEPTED");
            m.put("connectionRequestId", activeConn.getId());
            m.put("canChat", true);
        } else if ("PENDING".equalsIgnoreCase(activeConn.getStatus())) {
            boolean sentByMe = activeConn.getRequester().getId().equals(me.getId());
            m.put("connectionStatus", sentByMe ? "PENDING_SENT" : "PENDING_RECEIVED");
            m.put("connectionRequestId", activeConn.getId());
            m.put("canChat", false);
        } else {
            m.put("connectionStatus", "NONE");
            m.put("connectionRequestId", null);
            m.put("canChat", false);
        }
        return m;
    }

    @GetMapping("/me/follows")
    public Map<String, Object> myFollows(HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        List<UserFollow> followerRows = followRepository.findByFollowing(me);
        List<UserFollow> followingRows = followRepository.findByFollower(me);

        Set<Long> myFollowingIds = new HashSet<>();
        for (UserFollow uf : followingRows) {
            if (uf.getFollowing() != null && uf.getFollowing().getId() != null) {
                myFollowingIds.add(uf.getFollowing().getId());
            }
        }

        List<Map<String, Object>> followers = followerRows.stream()
                .filter(uf -> uf.getFollower() != null)
                .sorted(Comparator.comparing(UserFollow::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(uf -> toFollowMemberMap(uf.getFollower(), uf.getCreatedAt(), myFollowingIds.contains(uf.getFollower().getId())))
                .toList();

        Set<String> seenEmails = new HashSet<>();
        List<Map<String, Object>> following = new ArrayList<>();
        followingRows.stream()
                .filter(uf -> uf.getFollowing() != null)
                .sorted(Comparator.comparing(UserFollow::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .forEach(uf -> {
                    UserAccount target = uf.getFollowing();
                    if (target.getEmail() != null && !target.getEmail().isBlank()) {
                        seenEmails.add(target.getEmail().trim().toLowerCase(Locale.ROOT));
                    }
                    following.add(toFollowMemberMap(target, uf.getCreatedAt(), true));
                });

        if (brandFollowRepository != null && me.getEmail() != null && !me.getEmail().isBlank()) {
            for (com.talentplatform.brand.model.BrandFollow bf :
                    brandFollowRepository.findByFollowerEmailIgnoreCaseOrderByFollowedAtDesc(me.getEmail().trim())) {
                String bEmail = bf.getBrandEmail() != null ? bf.getBrandEmail().trim().toLowerCase(Locale.ROOT) : "";
                if (!bEmail.isEmpty() && seenEmails.contains(bEmail)) continue;
                Map<String, Object> bm = new LinkedHashMap<>();
                bm.put("id", null);
                bm.put("kind", "BRAND");
                bm.put("brandEmail", bEmail);
                bm.put("fullName", bf.getBrandCompanyName() != null && !bf.getBrandCompanyName().isBlank()
                        ? bf.getBrandCompanyName() : "Brand Partner");
                bm.put("role", "BRAND");
                bm.put("roleDisplayName", "Brand");
                bm.put("category", "Brand");
                bm.put("city", "");
                bm.put("avatarUrl", "");
                bm.put("verified", false);
                bm.put("following", true);
                bm.put("followedAt", bf.getFollowedAt() != null ? bf.getFollowedAt().toString() : "");
                if (brandProfileRepository != null && !bEmail.isEmpty()) {
                    brandProfileRepository.findByAccountEmailIgnoreCase(bEmail).ifPresent(bp -> {
                        if (bp.getLogoUrl() != null && !bp.getLogoUrl().isBlank()) bm.put("avatarUrl", bp.getLogoUrl());
                        if (bp.getIndustryCategory() != null && !bp.getIndustryCategory().isBlank()) bm.put("category", bp.getIndustryCategory());
                        if (bp.getBillingState() != null && !bp.getBillingState().isBlank()) bm.put("city", bp.getBillingState());
                    });
                }
                following.add(bm);
            }
        }

        List<UserLike> likeRows = likeRepository.findByLikedUser(me);
        List<Map<String, Object>> likes = likeRows.stream()
                .filter(ul -> ul.getLiker() != null)
                .sorted(Comparator.comparing(UserLike::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(ul -> toFollowMemberMap(ul.getLiker(), ul.getCreatedAt(), myFollowingIds.contains(ul.getLiker().getId())))
                .toList();

        List<NetworkConnection> connRows = networkConnectionRepository.findAcceptedForUser(me);
        Set<Long> seenConnIds = new HashSet<>();
        List<Map<String, Object>> connections = new ArrayList<>();
        for (NetworkConnection nc : connRows) {
            UserAccount other = (nc.getRequester() != null && me.getId().equals(nc.getRequester().getId()))
                    ? nc.getRecipient() : nc.getRequester();
            if (other == null || other.getId() == null || !seenConnIds.add(other.getId())) continue;
            LocalDateTime ts = nc.getRespondedAt() != null ? nc.getRespondedAt() : nc.getCreatedAt();
            Map<String, Object> cm = toFollowMemberMap(other, ts, myFollowingIds.contains(other.getId()));
            cm.put("connectionId", nc.getId());
            connections.add(cm);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("followersCount", followers.size());
        out.put("followingCount", following.size());
        out.put("likesCount", likes.size());
        out.put("connectionsCount", connections.size());
        out.put("followers", followers);
        out.put("following", following);
        out.put("likes", likes);
        out.put("connections", connections);
        return out;
    }

    private Map<String, Object> toFollowMemberMap(UserAccount u, LocalDateTime followedAt, boolean isFollowing) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("kind", "USER");
        m.put("fullName", u.getOrganizationName() != null && !u.getOrganizationName().isBlank() && u.getRole() != UserRole.ACTOR && u.getRole() != UserRole.INFLUENCER && u.getRole() != UserRole.USER
                ? u.getOrganizationName()
                : (u.getFullName() != null ? u.getFullName() : "Member"));
        m.put("role", u.getRole() != null ? u.getRole().name() : "USER");
        m.put("roleDisplayName", u.getRole() != null ? u.getRole().getDisplayName() : "Member");
        m.put("category", u.getProfessionalCategory() != null ? u.getProfessionalCategory() : "");
        m.put("city", u.getCity() != null ? u.getCity() : "");
        m.put("avatarUrl", com.example.demo.service.PortalBridgeService.buildPhotoUrl(u.getProfilePhotoFileName()));
        m.put("verified", u.getVerificationStatus() == VerificationStatus.APPROVED);
        m.put("following", isFollowing);
        m.put("followedAt", followedAt != null ? followedAt.toString() : "");
        return m;
    }

    @PostMapping("/follow/{targetId}")
    public Map<String, Object> follow(@PathVariable("targetId") Long targetId, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        requirePassForSocialRequest(me);
        UserAccount target = userAccountRepository.findById(targetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (me.getId().equals(target.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot follow yourself.");
        }
        if (followRepository.findByFollowerAndFollowing(me, target).isEmpty()) {
            followRepository.save(new UserFollow(me, target));
            notificationRepository.save(new VendorNotification(
                    target,
                    "New Follower",
                    me.getFullName() + " (" + me.getRole().getDisplayName() + ") started following you.",
                    "NEW_FOLLOWER",
                    me.getId()
            ));
        }
        long count = followRepository.countByFollowing(target);
        syncCastingFollowersCount(target, count);
        return Map.of("following", true, "followersCount", count);
    }

    @DeleteMapping("/follow/{targetId}")
    public Map<String, Object> unfollow(@PathVariable("targetId") Long targetId, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        UserAccount target = userAccountRepository.findById(targetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        followRepository.findByFollowerAndFollowing(me, target).ifPresent(followRepository::delete);
        long count = followRepository.countByFollowing(target);
        syncCastingFollowersCount(target, count);
        return Map.of("following", false, "followersCount", count);
    }

    private void syncCastingFollowersCount(UserAccount target, long count) {
        if (castingCompanyRepository == null || target == null || target.getEmail() == null) return;
        if (target.getRole() != UserRole.CASTING) return;
        castingCompanyRepository.findByCompanyEmailIgnoreCase(target.getEmail()).ifPresent(company -> {
            company.setFollowersCount((int) Math.max(0L, count));
            castingCompanyRepository.save(company);
        });
    }

    @PostMapping("/like/{targetId}")
    public Map<String, Object> like(@PathVariable("targetId") Long targetId, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        requirePassForSocialRequest(me);
        UserAccount target = userAccountRepository.findById(targetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (me.getId().equals(target.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot like your own profile.");
        }
        if (likeRepository.findByLikerAndLikedUser(me, target).isEmpty()) {
            likeRepository.save(new UserLike(me, target));
            notificationRepository.save(new VendorNotification(
                    target,
                    "New Profile Like",
                    me.getFullName() + " (" + me.getRole().getDisplayName() + ") liked your profile.",
                    "NEW_LIKE",
                    me.getId()
            ));
        }
        return Map.of("liked", true, "likesCount", likeRepository.countByLikedUser(target));
    }

    @DeleteMapping("/like/{targetId}")
    public Map<String, Object> unlike(@PathVariable("targetId") Long targetId, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        UserAccount target = userAccountRepository.findById(targetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        likeRepository.findByLikerAndLikedUser(me, target).ifPresent(likeRepository::delete);
        return Map.of("liked", false, "likesCount", likeRepository.countByLikedUser(target));
    }

    // ==================== MY NETWORK MUTUAL CONNECTIONS ====================

    @GetMapping("/network")
    public Map<String, Object> networkOverview(HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        boolean activePass = hasPassForPlatformUser(me);

        DirectoryLookupContext ctx = buildLookupContext(me);
        List<NetworkConnection> accepted = networkConnectionRepository.findAcceptedForUser(me);
        Set<Long> connectedUserIds = new LinkedHashSet<>();
        List<Map<String, Object>> connections = new ArrayList<>();
        for (NetworkConnection nc : accepted) {
            UserAccount other = nc.getRequester().getId().equals(me.getId()) ? nc.getRecipient() : nc.getRequester();
            if (other.getRole() == UserRole.ADMIN || other.isSuspended()
                    || other.getVerificationStatus() != VerificationStatus.APPROVED
                    || !isNetworkRoleAllowed(me, other)
                    || !connectedUserIds.add(other.getId())) {
                continue;
            }
            Map<String, Object> row = toMemberSummary(me, other, ctx);
            row.put("connectionId", nc.getId());
            row.put("connectedAt", String.valueOf(nc.getRespondedAt() != null ? nc.getRespondedAt() : nc.getCreatedAt()));
            connections.add(row);
        }

        List<Map<String, Object>> incomingRequests = networkConnectionRepository
                .findByRecipientAndStatusOrderByCreatedAtDesc(me, "PENDING").stream()
                .filter(nc -> isNetworkRoleAllowed(me, nc.getRequester()))
                .filter(nc -> !connectedUserIds.contains(nc.getRequester().getId()))
                .map(nc -> {
                    Map<String, Object> row = toMemberSummary(me, nc.getRequester(), ctx);
                    row.put("requestId", nc.getId());
                    row.put("requestedAt", String.valueOf(nc.getCreatedAt()));
                    return row;
                })
                .toList();

        List<Map<String, Object>> outgoingRequests = networkConnectionRepository
                .findByRequesterAndStatusOrderByCreatedAtDesc(me, "PENDING").stream()
                .filter(nc -> isNetworkRoleAllowed(me, nc.getRecipient()))
                .filter(nc -> !connectedUserIds.contains(nc.getRecipient().getId()))
                .map(nc -> {
                    Map<String, Object> row = toMemberSummary(me, nc.getRecipient(), ctx);
                    row.put("requestId", nc.getId());
                    row.put("requestedAt", String.valueOf(nc.getCreatedAt()));
                    return row;
                })
                .toList();

        Set<Long> pendingIds = new HashSet<>();
        incomingRequests.forEach(m -> pendingIds.add((Long) m.get("id")));
        outgoingRequests.forEach(m -> pendingIds.add((Long) m.get("id")));

        List<Map<String, Object>> discover = userAccountRepository.findAll().stream()
                .filter(u -> !u.getId().equals(me.getId()))
                .filter(u -> u.getRole() != UserRole.ADMIN && !u.isSuspended())
                .filter(u -> u.getVerificationStatus() == VerificationStatus.APPROVED)
                .filter(u -> isNetworkRoleAllowed(me, u))
                .filter(u -> !connectedUserIds.contains(u.getId()) && !pendingIds.contains(u.getId()))
                .map(u -> toMemberSummary(me, u, ctx))
                .toList();

        if (!activePass) {
            connections = connections.stream().map(this::redactSocialMemberMap).toList();
            incomingRequests = incomingRequests.stream().map(this::redactSocialMemberMap).toList();
            outgoingRequests = outgoingRequests.stream().map(this::redactSocialMemberMap).toList();
            discover = discover.stream().map(this::redactSocialMemberMap).toList();
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("hasActivePass", activePass);
        out.put("connections", connections);
        out.put("incomingRequests", incomingRequests);
        out.put("outgoingRequests", outgoingRequests);
        out.put("discover", discover);
        return out;
    }

    @PostMapping("/network/connect/{targetId}")
    public Map<String, Object> requestConnection(@PathVariable("targetId") Long targetId, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        UserAccount target = userAccountRepository.findById(targetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Member not found."));
        return connectAccounts(me, target);
    }

    @PostMapping("/network/connect-entity")
    public Map<String, Object> requestEntityConnection(@RequestBody(required = false) Map<String, Object> body, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        if (body == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target identifier is required.");
        }
        UserAccount target = resolveTargetUser(me, body);
        Map<String, Object> res = new LinkedHashMap<>(connectAccounts(me, target));
        res.put("targetUserId", target.getId());
        res.put("targetName", target.getOrganizationName() != null && !target.getOrganizationName().isBlank()
                ? target.getOrganizationName() : target.getFullName());
        return res;
    }

    @PostMapping("/network/statuses")
    public Map<String, Object> networkStatuses(@RequestBody(required = false) Map<String, Object> body, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        Map<Long, String> byUserId = new HashMap<>();
        Long myId = me.getId();
        for (NetworkConnection nc : networkConnectionRepository.findAll()) {
            if (nc.getRequester() == null || nc.getRecipient() == null) continue;
            Long reqId = nc.getRequester().getId();
            Long recId = nc.getRecipient().getId();
            Long otherId = myId.equals(reqId) ? recId : (myId.equals(recId) ? reqId : null);
            if (otherId == null) continue;
            String st = nc.getStatus();
            if ("ACCEPTED".equalsIgnoreCase(st)) {
                byUserId.put(otherId, "ACCEPTED");
            } else if ("PENDING".equalsIgnoreCase(st) && !"ACCEPTED".equals(byUserId.get(otherId))) {
                byUserId.put(otherId, myId.equals(reqId) ? "PENDING_SENT" : "PENDING_RECEIVED");
            }
        }

        Map<String, String> userStatuses = new LinkedHashMap<>();
        for (Long uid : parseLongList(body == null ? null : body.get("userIds"))) {
            userStatuses.put(String.valueOf(uid), byUserId.getOrDefault(uid, "NONE"));
        }
        Map<String, String> talentStatuses = new LinkedHashMap<>();
        for (Long tid : parseLongList(body == null ? null : body.get("talentIds"))) {
            Long uid = resolveUserIdByTalentId(tid);
            talentStatuses.put(String.valueOf(tid), uid == null ? "NONE" : byUserId.getOrDefault(uid, "NONE"));
        }
        Map<String, String> artistStatuses = new LinkedHashMap<>();
        for (Long aid : parseLongList(body == null ? null : body.get("artistIds"))) {
            Long uid = resolveUserIdByArtistId(aid);
            artistStatuses.put(String.valueOf(aid), uid == null ? "NONE" : byUserId.getOrDefault(uid, "NONE"));
        }
        Map<String, String> bookingStatuses = new LinkedHashMap<>();
        for (Long bid : parseLongList(body == null ? null : body.get("bookingIds"))) {
            Long uid = resolveUserIdByBookingId(me, bid);
            bookingStatuses.put(String.valueOf(bid), uid == null ? "NONE" : byUserId.getOrDefault(uid, "NONE"));
        }
        return Map.of(
                "userStatuses", userStatuses,
                "talentStatuses", talentStatuses,
                "artistStatuses", artistStatuses,
                "bookingStatuses", bookingStatuses
        );
    }

    private List<Long> parseLongList(Object raw) {
        if (!(raw instanceof Collection<?> col)) return List.of();
        List<Long> out = new ArrayList<>();
        for (Object item : col) {
            Long v = parseNullableLong(item);
            if (v != null) out.add(v);
        }
        return out;
    }

    private Optional<UserAccount> findUserByEmail(String emailRaw) {
        String email = emailRaw == null ? "" : emailRaw.trim().toLowerCase(Locale.ROOT);
        if (email.isEmpty()) return Optional.empty();
        return userAccountRepository.findByEmailAndRole(email, UserRole.ACTOR)
                .or(() -> userAccountRepository.findByEmailAndRole(email, UserRole.INFLUENCER))
                .or(() -> userAccountRepository.findFirstByEmailIgnoreCase(email));
    }

    private Long resolveUserIdByTalentId(Long talentId) {
        if (talentId == null || talentProfileRepository == null) return null;
        return talentProfileRepository.findById(talentId)
                .map(tp -> {
                    Optional<UserAccount> existing = findUserByEmail(tp.getAccountEmail());
                    if (existing.isPresent()) return existing.get().getId();
                    String fullName = tp.getFullName() == null ? "" : tp.getFullName().trim();
                    if (!fullName.isEmpty()) {
                        Optional<UserAccount> byName = userAccountRepository.findAll().stream()
                                .filter(u -> fullName.equalsIgnoreCase(u.getFullName() == null ? "" : u.getFullName().trim()))
                                .findFirst();
                        if (byName.isPresent()) return byName.get().getId();
                    }
                    String synthEmail = (tp.getAccountEmail() != null && !tp.getAccountEmail().isBlank())
                            ? tp.getAccountEmail().trim().toLowerCase(Locale.ROOT)
                            : ("creator-" + tp.getId() + "@talent.entertainmentworld.in");
                    Optional<UserAccount> existingSynth = userAccountRepository.findFirstByEmailIgnoreCase(synthEmail);
                    if (existingSynth.isPresent()) return existingSynth.get().getId();
                    UserRole role = String.valueOf(tp.getCategory() == null ? "" : tp.getCategory()).toUpperCase(Locale.ROOT).contains("INFLUENCER")
                            ? UserRole.INFLUENCER : UserRole.ACTOR;
                    UserAccount created = userAccountRepository.save(new UserAccount(
                            fullName.isEmpty() ? ("Creator #" + tp.getId()) : fullName,
                            synthEmail,
                            "ew-auto-" + tp.getId(),
                            role
                    ));
                    return created.getId();
                })
                .orElse(null);
    }

    private Long resolveUserIdByArtistId(Long artistId) {
        if (artistId == null || artistProfileRepository == null) return null;
        return artistProfileRepository.findById(artistId)
                .flatMap(ap -> findUserByEmail(ap.getEmail()))
                .map(UserAccount::getId)
                .orElse(null);
    }

    private Long resolveUserIdByBookingId(UserAccount me, Long bookingId) {
        if (bookingId == null || categoryVendorBookingRepository == null) return null;
        return categoryVendorBookingRepository.findById(bookingId)
                .map(b -> {
                    boolean isVendor = b.getVendor() != null && b.getVendor().getId().equals(me.getId());
                    UserAccount other = isVendor ? b.getOrganizer() : b.getVendor();
                    return other == null ? null : other.getId();
                })
                .orElse(null);
    }

    private UserAccount resolveTargetUser(UserAccount me, Map<String, Object> body) {
        Long targetUserId = parseNullableLong(body.get("targetUserId"));
        if (targetUserId != null) {
            return userAccountRepository.findById(targetUserId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Member not found."));
        }
        Long talentId = parseNullableLong(body.get("talentId"));
        if (talentId != null) {
            Long uid = resolveUserIdByTalentId(talentId);
            if (uid != null) {
                return userAccountRepository.findById(uid)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Creator user account not found."));
            }
        }
        Long artistId = parseNullableLong(body.get("artistId"));
        if (artistId != null) {
            Long uid = resolveUserIdByArtistId(artistId);
            if (uid != null) {
                return userAccountRepository.findById(uid)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Artist user account not found."));
            }
        }
        Long cvBookingId = parseNullableLong(body.get("categoryVendorBookingId"));
        if (cvBookingId != null) {
            Long uid = resolveUserIdByBookingId(me, cvBookingId);
            if (uid != null) {
                return userAccountRepository.findById(uid)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking user account not found."));
            }
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Member account not found for Mutual Connect.");
    }

    private static Long parseNullableLong(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s) || "undefined".equalsIgnoreCase(s)) return null;
        try {
            return Long.valueOf(s);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static boolean isNetworkRoleAllowed(UserAccount me, UserAccount other) {
        if (me == null || other == null || me.getRole() == null || other.getRole() == null) {
            return true;
        }
        boolean meCasting = me.getRole() == UserRole.CASTING;
        boolean otherCasting = other.getRole() == UserRole.CASTING;
        boolean meBlockedForCasting = me.getRole() == UserRole.BRAND || me.getRole() == UserRole.USER;
        boolean otherBlockedForCasting = other.getRole() == UserRole.BRAND || other.getRole() == UserRole.USER;
        return !((meCasting && otherBlockedForCasting) || (otherCasting && meBlockedForCasting));
    }

    private Map<String, Object> connectAccounts(UserAccount me, UserAccount target) {
        if (me.getId().equals(target.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot connect with yourself.");
        }
        if (!isNetworkRoleAllowed(me, target)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Casting Company workspace does not support connections with Brand or User accounts."
            );
        }
        requirePassForSocialRequest(me);

        List<NetworkConnection> existing = networkConnectionRepository.findBetweenUsers(me, target);
        Optional<NetworkConnection> acceptedOpt = existing.stream()
                .filter(nc -> "ACCEPTED".equalsIgnoreCase(nc.getStatus()))
                .findFirst();
        if (acceptedOpt.isPresent()) {
            return Map.of("status", "ACCEPTED", "requestId", acceptedOpt.get().getId(), "mutual", true);
        }

        // If the target already sent a pending request to me, sending a request back mutually accepts it.
        Optional<NetworkConnection> inversePending = existing.stream()
                .filter(nc -> "PENDING".equalsIgnoreCase(nc.getStatus()) && nc.getRequester().getId().equals(target.getId()))
                .findFirst();
        if (inversePending.isPresent()) {
            NetworkConnection nc = inversePending.get();
            nc.setStatus("ACCEPTED");
            nc.setRespondedAt(LocalDateTime.now());
            NetworkConnection saved = networkConnectionRepository.save(nc);
            notifyMutualAcceptance(target, me, saved.getId());
            return Map.of("status", "ACCEPTED", "requestId", saved.getId(), "mutual", true);
        }

        Optional<NetworkConnection> myPending = existing.stream()
                .filter(nc -> "PENDING".equalsIgnoreCase(nc.getStatus()) && nc.getRequester().getId().equals(me.getId()))
                .findFirst();
        if (myPending.isPresent()) {
            return Map.of("status", "PENDING", "requestId", myPending.get().getId(), "mutual", false);
        }

        NetworkConnection nc = networkConnectionRepository.findByRequesterAndRecipient(me, target)
                .orElseGet(NetworkConnection::new);
        nc.setRequester(me);
        nc.setRecipient(target);
        nc.setStatus("PENDING");
        nc.setCreatedAt(LocalDateTime.now());
        nc.setRespondedAt(null);
        NetworkConnection saved = networkConnectionRepository.save(nc);

        notificationRepository.save(new VendorNotification(
                target,
                "New Connection Request",
                me.getFullName() + " (" + me.getRole().getDisplayName() + ") wants to connect with you in My Network.",
                "CONNECTION_REQUEST",
                saved.getId()
        ));
        return Map.of("status", "PENDING", "requestId", saved.getId(), "mutual", false);
    }

    @PostMapping("/network/requests/{requestId}/accept")
    public Map<String, Object> acceptConnection(@PathVariable("requestId") Long requestId, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        requirePassForSocialRequest(me);
        NetworkConnection nc = networkConnectionRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found."));
        if (!nc.getRecipient().getId().equals(me.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the recipient can accept this connection request.");
        }
        nc.setStatus("ACCEPTED");
        nc.setRespondedAt(LocalDateTime.now());
        NetworkConnection saved = networkConnectionRepository.save(nc);
        notifyMutualAcceptance(nc.getRequester(), me, saved.getId());
        return Map.of("status", "ACCEPTED", "requestId", saved.getId(), "mutual", true);
    }

    @PostMapping("/network/requests/{requestId}/decline")
    public Map<String, Object> declineConnection(@PathVariable("requestId") Long requestId, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        NetworkConnection nc = networkConnectionRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found."));
        if (!nc.getRecipient().getId().equals(me.getId()) && !nc.getRequester().getId().equals(me.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        nc.setStatus("DECLINED");
        nc.setRespondedAt(LocalDateTime.now());
        NetworkConnection saved = networkConnectionRepository.save(nc);
        return Map.of("status", "DECLINED", "requestId", saved.getId(), "mutual", false);
    }

    @DeleteMapping("/network/connections/{targetId}")
    public Map<String, Object> removeConnection(@PathVariable("targetId") Long targetId, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        UserAccount target = userAccountRepository.findById(targetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Member not found."));
        List<NetworkConnection> between = networkConnectionRepository.findBetweenUsers(me, target);
        if (!between.isEmpty()) {
            networkConnectionRepository.deleteAll(between);
        }
        return Map.of("removed", true);
    }

    private void notifyMutualAcceptance(UserAccount requester, UserAccount acceptor, Long connectionId) {
        notificationRepository.save(new VendorNotification(
                requester,
                "Connection Request Accepted",
                acceptor.getFullName() + " accepted your connection request. You can now chat in My Network.",
                "CONNECTION_ACCEPTED",
                connectionId
        ));
    }

    private void requireMutualConnection(UserAccount me, UserAccount other) {
        if (me.getId().equals(other.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot chat with yourself.");
        }
        List<NetworkConnection> between = networkConnectionRepository.findBetweenUsers(me, other);
        boolean isBlocked = between.stream().anyMatch(nc -> "BLOCKED".equalsIgnoreCase(nc.getStatus()));
        if (isBlocked) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Messaging is blocked between these accounts.");
        }
        if (!networkConnectionRepository.existsAcceptedBetween(me, other)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Both members must mutually accept a connection in My Network before chatting."
            );
        }
    }

    @GetMapping("/block-status/{otherUserId}")
    public Map<String, Object> getBlockStatus(@PathVariable("otherUserId") Long otherUserId, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        UserAccount other = userAccountRepository.findById(otherUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        List<NetworkConnection> between = networkConnectionRepository.findBetweenUsers(me, other);
        NetworkConnection blocked = between.stream()
                .filter(nc -> "BLOCKED".equalsIgnoreCase(nc.getStatus()))
                .findFirst().orElse(null);
        boolean isBlocked = blocked != null;
        boolean blockedByMe = isBlocked && blocked.getRequester() != null && blocked.getRequester().getId().equals(me.getId());
        return Map.of(
                "blocked", isBlocked,
                "blockedByMe", blockedByMe,
                "blockedByOther", isBlocked && !blockedByMe,
                "otherUserId", otherUserId
        );
    }

    @PostMapping("/block/{otherUserId}")
    public Map<String, Object> blockUser(@PathVariable("otherUserId") Long otherUserId, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        if (me.getId().equals(otherUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot block your own account.");
        }
        UserAccount other = userAccountRepository.findById(otherUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        List<NetworkConnection> between = networkConnectionRepository.findBetweenUsers(me, other);
        NetworkConnection nc = between.isEmpty() ? new NetworkConnection() : between.get(0);
        nc.setRequester(me);
        nc.setRecipient(other);
        nc.setStatus("BLOCKED");
        nc.setRespondedAt(LocalDateTime.now());
        networkConnectionRepository.save(nc);
        return Map.of("blocked", true, "blockedByMe", true, "blockedByOther", false, "otherUserId", otherUserId);
    }

    @PostMapping("/unblock/{otherUserId}")
    public Map<String, Object> unblockUser(@PathVariable("otherUserId") Long otherUserId, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        UserAccount other = userAccountRepository.findById(otherUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        List<NetworkConnection> between = networkConnectionRepository.findBetweenUsers(me, other);
        NetworkConnection blocked = between.stream()
                .filter(nc -> "BLOCKED".equalsIgnoreCase(nc.getStatus()))
                .findFirst().orElse(null);
        if (blocked != null) {
            if (blocked.getRequester() == null || !blocked.getRequester().getId().equals(me.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the account that blocked can unblock.");
            }
            blocked.setStatus("ACCEPTED");
            blocked.setRespondedAt(LocalDateTime.now());
            networkConnectionRepository.save(blocked);
        }
        return Map.of("blocked", false, "blockedByMe", false, "blockedByOther", false, "otherUserId", otherUserId);
    }

    // ==================== SHARED CHAT ====================

    @GetMapping("/chat/{otherUserId}")
    public List<Map<String, Object>> getConversation(@PathVariable("otherUserId") Long otherUserId, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        UserAccount other = userAccountRepository.findById(otherUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipient not found."));
        requireMutualConnection(me, other);
        List<Map<String, Object>> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ChatMessage m : chatMessageRepository.findConversation(me, other)) {
            list.add(Map.<String, Object>of(
                    "id", m.getId(),
                    "senderId", m.getSender().getId(),
                    "senderName", m.getSender().getFullName(),
                    "messageText", m.getMessageText(),
                    "sentAt", String.valueOf(m.getSentAt())
            ));
            seen.add(m.getSender().getId() + "::" + m.getMessageText());
        }
        UserAccount brandUser = me.getRole() == UserRole.BRAND ? me : (other.getRole() == UserRole.BRAND ? other : null);
        UserAccount profUser = (me.getRole() == UserRole.ACTOR || me.getRole() == UserRole.INFLUENCER)
                ? me : ((other.getRole() == UserRole.ACTOR || other.getRole() == UserRole.INFLUENCER) ? other : null);
        if (brandUser != null && profUser != null && brandChatRepository != null && brandProfileRepository != null && talentProfileRepository != null) {
            var bpOpt = brandProfileRepository.findByAccountEmailIgnoreCase(brandUser.getEmail());
            var tpOpt = talentProfileRepository.findByAccountEmailIgnoreCase(profUser.getEmail());
            if (bpOpt.isPresent() && tpOpt.isPresent()) {
                for (com.talentplatform.brand.model.ChatMessage bm :
                        brandChatRepository.findByBrandIdAndTalentIdOrderBySentAtAsc(bpOpt.get().getId(), tpOpt.get().getId())) {
                    if (!"BRAND".equalsIgnoreCase(bm.getSenderType())) continue;
                    String key = brandUser.getId() + "::" + bm.getMessage();
                    if (seen.add(key)) {
                        list.add(Map.<String, Object>of(
                                "id", "brand-" + bm.getId(),
                                "senderId", brandUser.getId(),
                                "senderName", bpOpt.get().getBrandName() != null ? bpOpt.get().getBrandName() : brandUser.getFullName(),
                                "messageText", bm.getMessage() == null ? "" : bm.getMessage(),
                                "sentAt", String.valueOf(bm.getSentAt())
                        ));
                    }
                }
                list.sort(Comparator.comparing(m -> String.valueOf(m.get("sentAt"))));
            }
        }
        return list;
    }

    @PostMapping("/chat")
    public Map<String, Object> sendMessage(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        requirePassForSocialRequest(me);
        Long recipientId = Long.valueOf(String.valueOf(body.get("recipientId")));
        String text = String.valueOf(body.getOrDefault("messageText", "")).trim();
        if (text.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message cannot be empty.");
        }
        UserAccount recipient = userAccountRepository.findById(recipientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipient not found."));
        requireMutualConnection(me, recipient);

        ChatMessage msg = new ChatMessage();
        msg.setSender(me);
        msg.setRecipient(recipient);
        msg.setContextType(String.valueOf(body.getOrDefault("contextType", "GENERAL")));
        msg.setMessageText(text);
        msg.setSentAt(LocalDateTime.now());
        ChatMessage saved = chatMessageRepository.save(msg);

        notificationRepository.save(new VendorNotification(
                recipient,
                "New Message from " + me.getFullName(),
                text.length() > 100 ? text.substring(0, 100) + "..." : text,
                "NEW_MESSAGE",
                me.getId()
        ));

        return Map.of(
                "id", saved.getId(),
                "senderId", me.getId(),
                "senderName", me.getFullName(),
                "messageText", saved.getMessageText(),
                "sentAt", String.valueOf(saved.getSentAt())
        );
    }

    // ==================== SUPPORT TICKETS ====================

    @GetMapping("/support")
    public List<?> myTickets(HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        if (sharedPlatformService != null) {
            return sharedPlatformService.listSupportTickets(me, null, null);
        }
        return supportTicketRepository.findByUserOrderByCreatedAtDesc(me);
    }

    @PostMapping("/support")
    public Object createTicket(@RequestBody Map<String, String> body, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        if (sharedPlatformService != null) {
            Map<String, Object> payload = new LinkedHashMap<>();
            if (body != null) {
                payload.putAll(body);
            }
            return sharedPlatformService.createSupportTicket(me, payload);
        }
        SupportTicket t = new SupportTicket();
        t.setUser(me);
        t.setSubject(body.getOrDefault("subject", "Support Request"));
        t.setDescription(body.getOrDefault("description", ""));
        t.setStatus("OPEN");
        t.setCreatedAt(LocalDateTime.now());
        return supportTicketRepository.save(t);
    }

    // ==================== REFERRAL CODE SYSTEM ====================

    @GetMapping("/referral")
    public Map<String, Object> myReferral(HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        String code = com.example.demo.service.PortalBridgeService.ensureReferralCode(me, userAccountRepository);
        List<Map<String, Object>> referredUsers = userAccountRepository
                .findByReferredByCodeIgnoreCaseOrderByIdDesc(code).stream()
                .map(u -> Map.<String, Object>of(
                        "id", u.getId(),
                        "fullName", u.getFullName(),
                        "role", u.getRole().getDisplayName(),
                        "createdAt", u.getCreatedAt() == null ? "" : u.getCreatedAt().toString()
                )).toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("referralCode", me.getReferralCode());
        out.put("referralCount", Math.max(me.getReferralCount(), referredUsers.size()));
        out.put("referredByCode", me.getReferredByCode() == null ? "" : me.getReferredByCode());
        out.put("referredUsers", referredUsers);
        return out;
    }

    @PostMapping("/referral/apply")
    public Map<String, Object> applyReferral(@RequestBody Map<String, String> body, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request);
        if (me.getReferredByCode() != null && !me.getReferredByCode().isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already applied referral code: " + me.getReferredByCode());
        }
        String code = body.getOrDefault("referralCode", "").trim().toUpperCase(java.util.Locale.ROOT);
        if (code.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a referral code.");
        }
        UserAccount referrer = userAccountRepository.findByReferralCodeIgnoreCase(code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invalid referral code."));
        if (referrer.getId().equals(me.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot apply your own referral code.");
        }

        me.setReferredByCode(referrer.getReferralCode());
        referrer.setReferralCount(referrer.getReferralCount() + 1);
        userAccountRepository.save(me);
        userAccountRepository.save(referrer);

        notificationRepository.save(new VendorNotification(
                referrer,
                "New Referral Joined!",
                me.getFullName() + " (" + me.getRole().getDisplayName() + ") used your referral code " + referrer.getReferralCode() + ".",
                "REFERRAL_JOINED",
                me.getId()
        ));

        return Map.of(
                "applied", true,
                "referredByCode", referrer.getReferralCode(),
                "referrerName", referrer.getFullName()
        );
    }

    private boolean hasPassForPlatformUser(UserAccount me) {
        if (me == null) return false;
        if (me.getRole() == UserRole.CASTING) {
            if (castingCompanyRepository == null || me.getEmail() == null) return false;
            return castingCompanyRepository.findByCompanyEmailIgnoreCase(me.getEmail())
                    .map(c -> sessionAuthHelper != null ? sessionAuthHelper.hasActivePass(c) : c.isSubscriptionActive())
                    .orElse(false);
        }
        if (me.getRole() == UserRole.INVESTOR) {
            if (investorProfileRepository == null) return false;
            return investorProfileRepository.findByUserAccountId(me.getId())
                    .map(p -> {
                        String t = p.getSubscriptionTier() == null ? "FREE" : p.getSubscriptionTier().trim().toUpperCase(Locale.ROOT);
                        if ("FREE".equals(t)) return false;
                        return p.getPlanExpiryDate() == null || !p.getPlanExpiryDate().isBefore(LocalDateTime.now());
                    }).orElse(false);
        }
        return true;
    }

    private void requirePassForSocialRequest(UserAccount me) {
        if (!hasPassForPlatformUser(me)) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Take a subscription pass inside your dashboard to connect, follow, message, or view profiles.");
        }
    }

    private Map<String, Object> redactSocialMemberMap(Map<String, Object> orig) {
        Map<String, Object> m = new LinkedHashMap<>(orig);
        Object idVal = m.get("id");
        m.put("fullName", idVal != null ? ("Locked Member #" + idVal) : "Locked Member");
        m.put("organizationName", "Locked Organization");
        m.put("bio", "Take a subscription pass inside your dashboard to view member profiles and reels.");
        m.put("profilePhotoUrl", "");
        m.put("avatarUrl", "");
        m.put("email", "****@locked");
        m.put("phone", "+91 ******");
        m.put("videos", List.of());
        m.put("moviePromos", List.of());
        m.put("availability", List.of());
        m.put("requiresPass", true);
        return m;
    }
}
