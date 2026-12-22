package com.example.demo.service;

import com.example.demo.model.CastingPost;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorNotification;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.CastingPostRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.service.FileStorageService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class CastingPostService {

    private final CastingPostRepository postRepository;
    private final CastingCompanyRepository companyRepository;
    private final CastingProjectRepository projectRepository;
    private final UserAccountRepository userAccountRepository;
    private final VendorNotificationRepository notificationRepository;
    private final FileStorageService fileStorageService;

    public CastingPostService(CastingPostRepository postRepository,
                              CastingCompanyRepository companyRepository,
                              CastingProjectRepository projectRepository,
                              UserAccountRepository userAccountRepository,
                              VendorNotificationRepository notificationRepository,
                              FileStorageService fileStorageService) {
        this.postRepository = postRepository;
        this.companyRepository = companyRepository;
        this.projectRepository = projectRepository;
        this.userAccountRepository = userAccountRepository;
        this.notificationRepository = notificationRepository;
        this.fileStorageService = fileStorageService;
    }

    @Transactional
    public int purgeExpiredPosts() {
        List<CastingPost> expired = postRepository.findByPostDateBefore(LocalDate.now());
        if (expired.isEmpty()) {
            return 0;
        }
        postRepository.deleteAll(expired);
        return expired.size();
    }

    @Transactional
    public List<Map<String, Object>> listPostsForCompany(CastingCompany company) {
        purgeExpiredPosts();
        return postRepository.findByCastingCompanyIdOrderByIdDesc(company.getId()).stream()
                .sorted(Comparator.comparing(CastingPost::isPinned).reversed())
                .map(p -> toPostMap(p, company))
                .toList();
    }

    @Transactional
    public List<Map<String, Object>> listPromotionalPostsForDashboard(UserAccount viewer, String roleOverride) {
        purgeExpiredPosts();
        String viewerRole = isNotBlank(roleOverride)
                ? roleOverride.trim().toUpperCase(Locale.ROOT)
                : (viewer != null && viewer.getRole() != null ? viewer.getRole().name() : "USER");
        boolean countView = viewer == null || viewer.getRole() != UserRole.CASTING;
        List<CastingPost> matched = postRepository.findAllByOrderByIdDesc().stream()
                .filter(CastingPost::isBroadcasted)
                .filter(p -> {
                    if ("ADMIN".equals(viewerRole)) return true;
                    String targets = p.getTargetDashboards() == null ? "ALL" : p.getTargetDashboards().trim().toUpperCase(Locale.ROOT);
                    if (targets.isEmpty() || "ALL".equals(targets)) return true;
                    return Arrays.stream(targets.split(",")).map(String::trim).anyMatch(t -> t.equals(viewerRole) || "ALL".equals(t));
                })
                .sorted(Comparator.comparing(CastingPost::isPinned).reversed())
                .toList();
        if (countView && !matched.isEmpty()) {
            matched.forEach(p -> p.setViewsCount(p.getViewsCount() + 1));
            postRepository.saveAll(matched);
        }
        Map<Long, CastingCompany> companyCache = new HashMap<>();
        return matched.stream()
                .map(p -> {
                    CastingCompany c = companyCache.computeIfAbsent(
                            p.getCastingCompanyId(),
                            id -> companyRepository.findById(id).orElse(null)
                    );
                    return toPostMap(p, c);
                })
                .toList();
    }

    @Transactional
    public Map<String, Object> createPost(CastingCompany company, Map<String, Object> body) {
        purgeExpiredPosts();
        CastingPost p = new CastingPost();
        p.setCastingCompanyId(company.getId());
        applyPostFields(company, p, body);
        p.setCreatedAt(LocalDateTime.now());
        p.setUpdatedAt(LocalDateTime.now());

        CastingPost saved = postRepository.save(p);
        if (toBool(body.get("broadcastToAll"), true) && !"NONE".equalsIgnoreCase(saved.getTargetDashboards())) {
            dispatchPostBroadcast(company, saved, saved.getTargetDashboards());
        }
        return toPostMap(saved, company);
    }

    @Transactional
    public Map<String, Object> updatePost(CastingCompany company, Long id, Map<String, Object> body) {
        CastingPost p = postRepository.findByIdAndCastingCompanyId(id, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting post not found."));
        applyPostFields(company, p, body);
        p.setUpdatedAt(LocalDateTime.now());
        CastingPost saved = postRepository.save(p);
        if (toBool(body.get("broadcastToAll"), false) && !"NONE".equalsIgnoreCase(saved.getTargetDashboards())) {
            dispatchPostBroadcast(company, saved, saved.getTargetDashboards());
        }
        return toPostMap(saved, company);
    }

    private void applyPostFields(CastingCompany company, CastingPost p, Map<String, Object> body) {
        String desc = str(body.get("description"));
        if (!isNotBlank(desc)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Post description is required.");
        }

        Long projectId = parseLong(body.get("projectId"));
        String nextCategory = strOrDefault(body.get("category"), "CASTING_CALL").toUpperCase(Locale.ROOT);
        CastingProject linkedProject = null;
        if (projectId != null) {
            linkedProject = projectRepository.findByIdAndCompanyId(projectId, company.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Linked casting project not found."));
            String st = linkedProject.getStatus() == null ? "" : linkedProject.getStatus().trim().toUpperCase(Locale.ROOT);
            if ("REJECTED".equals(st) || "CANCELLED".equals(st) || "SENT".equals(st)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Cannot publish a post linked to an unaccepted or cancelled project (" + st + ").");
            }
            p.setProjectId(linkedProject.getId());
            p.setProjectTitle(linkedProject.getProjectTitle());
        } else if ("CASTING_CALL".equals(nextCategory)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Casting Call posts must be linked to an accepted project.");
        } else {
            p.setProjectId(null);
            p.setProjectTitle(null);
        }

        String title = trimOrNull(str(body.get("title")));
        if (!isNotBlank(title) && linkedProject != null) {
            title = linkedProject.getProjectTitle();
        }
        p.setTitle(title);
        p.setDescription(desc.trim());
        p.setPostType(strOrDefault(body.get("postType"), "ANNOUNCEMENT").toUpperCase(Locale.ROOT));
        p.setCategory(strOrDefault(body.get("category"), "CASTING_CALL").toUpperCase(Locale.ROOT));

        String targets = strOrDefault(body.get("targetDashboards"), "ALL").toUpperCase(Locale.ROOT);
        p.setTargetDashboards(targets.isBlank() ? "ALL" : targets);

        String city = trimOrNull(str(body.get("city")));
        if (!isNotBlank(city) && linkedProject != null && isNotBlank(linkedProject.getLocation())) {
            city = linkedProject.getLocation().trim();
        }
        if (!isNotBlank(city)) {
            city = trimOrNull(company.getCity());
        }
        p.setCity(city);

        String talentSought = trimOrNull(str(body.get("talentSought")));
        if (!isNotBlank(talentSought) && linkedProject != null && isNotBlank(linkedProject.getTargetCategory())) {
            talentSought = linkedProject.getTargetCategory().trim();
        }
        if (!isNotBlank(talentSought)) {
            talentSought = trimOrNull(company.getTalentSought());
        }
        p.setTalentSought(talentSought);

        p.setPostDate(parseDate(body.get("postDate") != null ? body.get("postDate") : body.get("eventDate")));
        p.setCtaLabel(trimOrNull(str(body.get("ctaLabel"))));

        String ctaLink = trimOrNull(str(body.get("ctaLink")));
        if (!isNotBlank(ctaLink) && isNotBlank(p.getCtaLabel()) && isNotBlank(company.getWebsite())) {
            ctaLink = company.getWebsite().trim();
        }
        p.setCtaLink(ctaLink);
        p.setTags(trimOrNull(str(body.get("tags"))));
        p.setPinned(toBool(body.get("pinned"), false));

        String mediaUrl = trimOrNull(str(body.get("videoUrl")));
        if (!isNotBlank(mediaUrl)) mediaUrl = trimOrNull(str(body.get("mediaUrl")));
        if (isNotBlank(mediaUrl)) p.setMediaFileName(mediaUrl);

        enforceMoviePosterLimit(company, p);
    }

    public static final int MAX_POSTERS_PER_MOVIE = 3;

    private boolean isMoviePosterPost(CastingPost p) {
        if (p == null) return false;
        return "MOVIE_POSTER".equalsIgnoreCase(p.getCategory()) || "POSTER".equalsIgnoreCase(p.getPostType());
    }

    private void enforceMoviePosterLimit(CastingCompany company, CastingPost candidate) {
        if (!isMoviePosterPost(candidate)) return;
        Long companyId = company.getId();
        Long projId = candidate.getProjectId();
        String normTitle = str(candidate.getTitle()).trim();
        if (projId == null && normTitle.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a Movie / Project or enter a Movie Title for your poster.");
        }
        long existingCount = postRepository.findByCastingCompanyIdOrderByIdDesc(companyId).stream()
                .filter(existing -> existing.getPostDate() == null || !existing.getPostDate().isBefore(LocalDate.now()))
                .filter(this::isMoviePosterPost)
                .filter(existing -> !Objects.equals(existing.getId(), candidate.getId()))
                .filter(existing -> {
                    if (projId != null) {
                        return Objects.equals(projId, existing.getProjectId());
                    }
                    return existing.getProjectId() == null && normTitle.equalsIgnoreCase(str(existing.getTitle()).trim());
                })
                .count();
        if (existingCount >= MAX_POSTERS_PER_MOVIE) {
            String movieLabel = isNotBlank(candidate.getProjectTitle()) ? candidate.getProjectTitle() : normTitle;
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Poster limit reached: Maximum " + MAX_POSTERS_PER_MOVIE + " posters allowed per movie (\"" + movieLabel + "\"). Delete an existing poster to post a new one."
            );
        }
    }

    @Transactional
    public Map<String, Object> broadcastPost(CastingCompany company, Long id, String targetDashboardsRaw) {
        CastingPost p = postRepository.findByIdAndCastingCompanyId(id, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting post not found."));
        String targets = isNotBlank(targetDashboardsRaw) ? targetDashboardsRaw.trim().toUpperCase(Locale.ROOT)
                : (isNotBlank(p.getTargetDashboards()) ? p.getTargetDashboards() : "ALL");
        p.setTargetDashboards(targets);
        dispatchPostBroadcast(company, p, targets);
        return toPostMap(postRepository.save(p), company);
    }

    @Transactional
    public Map<String, Object> togglePinPost(CastingCompany company, Long id) {
        CastingPost p = postRepository.findByIdAndCastingCompanyId(id, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting post not found."));
        p.setPinned(!p.isPinned());
        p.setUpdatedAt(LocalDateTime.now());
        return toPostMap(postRepository.save(p), company);
    }

    @Transactional
    public Map<String, Object> uploadPostMedia(CastingCompany company, Long postId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose an image or video file.");
        }
        CastingPost p = postRepository.findByIdAndCastingCompanyId(postId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting post not found."));
        String ct = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        String orig = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        boolean isVid = ct.startsWith("video/") || orig.matches(".*\\.(mp4|webm|mov|ogg|m4v)$");
        boolean isImg = ct.startsWith("image/") || orig.matches(".*\\.(png|jpe?g|gif|webp|avif|bmp)$");
        if (!isVid && !isImg) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only image or video files (JPG, PNG, WEBP, MP4, WebM, MOV) are supported.");
        }
        String storedPath = fileStorageService.store(file, "casting-posts");
        p.setMediaFileName(storedPath);
        if ("ANNOUNCEMENT".equalsIgnoreCase(p.getPostType()) || "CASTING_UPDATE".equalsIgnoreCase(p.getPostType())) {
            p.setPostType(isVid ? "VIDEO" : "PHOTO");
        }
        p.setUpdatedAt(LocalDateTime.now());
        return toPostMap(postRepository.save(p), company);
    }

    @Transactional
    public Map<String, Object> uploadPostBackground(CastingCompany company, Long postId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose a background image file.");
        }
        CastingPost p = postRepository.findByIdAndCastingCompanyId(postId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting post not found."));
        String ct = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        String orig = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        boolean isImg = ct.startsWith("image/") || orig.matches(".*\\.(png|jpe?g|gif|webp|avif|bmp)$");
        if (!isImg) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only image files (JPG, PNG, WEBP, AVIF) are supported for card background.");
        }
        String storedPath = fileStorageService.store(file, "casting-posts");
        p.setBackgroundImageFileName(storedPath);
        p.setUpdatedAt(LocalDateTime.now());
        return toPostMap(postRepository.save(p), company);
    }

    @Transactional
    public Map<String, Object> likePost(Long id) {
        CastingPost p = postRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting post not found."));
        p.setLikesCount(p.getLikesCount() + 1);
        return toPostMap(postRepository.save(p), companyRepository.findById(p.getCastingCompanyId()).orElse(null));
    }

    @Transactional
    public Map<String, Object> commentPost(String actorName, Long id, String comment) {
        if (!isNotBlank(comment)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Comment cannot be empty.");
        }
        CastingPost p = postRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting post not found."));
        String entry = (isNotBlank(actorName) ? actorName.trim() : "Member") + ": " + comment.trim();
        p.setCommentsLog(p.getCommentsLog() == null ? entry : p.getCommentsLog() + "\n" + entry);
        p.setUpdatedAt(LocalDateTime.now());
        return toPostMap(postRepository.save(p), companyRepository.findById(p.getCastingCompanyId()).orElse(null));
    }

    @Transactional
    public Map<String, Object> reviewPost(String actorName, Long id, Integer rating, String comment) {
        if (rating == null && !isNotBlank(comment)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please provide a rating (1-5) or review text.");
        }
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5.");
        }
        CastingPost p = postRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting post not found."));
        if (rating != null) {
            p.setRatingSum(p.getRatingSum() + rating);
            p.setRatingCount(p.getRatingCount() + 1);
        }
        String stars = rating != null ? ("★" + rating + "/5 ") : "";
        String body = isNotBlank(comment) ? comment.trim() : "Rated this casting post";
        String entry = (isNotBlank(actorName) ? actorName.trim() : "Member") + ": " + stars + body;
        p.setCommentsLog(p.getCommentsLog() == null ? entry : p.getCommentsLog() + "\n" + entry);
        p.setUpdatedAt(LocalDateTime.now());
        return toPostMap(postRepository.save(p), companyRepository.findById(p.getCastingCompanyId()).orElse(null));
    }

    @Transactional
    public void deletePost(CastingCompany company, Long id) {
        CastingPost p = postRepository.findByIdAndCastingCompanyId(id, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the publishing studio can delete this post."));
        postRepository.delete(p);
    }

    private int dispatchPostBroadcast(CastingCompany company, CastingPost p, String targetsRaw) {
        List<UserRole> roles = resolveTargetRoles(targetsRaw);
        List<UserAccount> recipients = userAccountRepository.findByRoleInOrderByIdDesc(roles);
        String companyEmail = company.getCompanyEmail() == null ? "" : company.getCompanyEmail().trim().toLowerCase(Locale.ROOT);
        String headline = isNotBlank(p.getTitle()) ? p.getTitle() : "Casting Studio Post";
        String bodyText = company.getCompanyName() + " shared a casting post: " + headline
                + (isNotBlank(p.getCity()) ? " (" + p.getCity() + ")" : "")
                + " — " + (p.getDescription().length() > 160 ? p.getDescription().substring(0, 160) + "..." : p.getDescription());
        int sent = 0;
        for (UserAccount u : recipients) {
            if (u.isSuspended()) continue;
            if (u.getEmail() != null && u.getEmail().trim().equalsIgnoreCase(companyEmail)) continue;
            if (u.getVerificationStatus() != null && u.getVerificationStatus() != VerificationStatus.APPROVED) continue;
            notificationRepository.save(new VendorNotification(
                    u,
                    "Casting Promo: " + headline,
                    bodyText,
                    "CASTING_PROMO_POST",
                    p.getId()
            ));
            sent++;
        }
        p.setBroadcasted(true);
        p.setNotifiedCount(p.getNotifiedCount() + sent);
        p.setUpdatedAt(LocalDateTime.now());
        postRepository.save(p);
        return sent;
    }

    private static List<UserRole> resolveTargetRoles(String targetsRaw) {
        List<UserRole> allDashboardRoles = List.of(
                UserRole.USER, UserRole.ACTOR, UserRole.INFLUENCER,
                UserRole.VENDOR, UserRole.EVENT_MANAGEMENT, UserRole.INVESTOR
        );
        if (!isNotBlank(targetsRaw) || "ALL".equalsIgnoreCase(targetsRaw.trim())) {
            return allDashboardRoles;
        }
        List<UserRole> parsed = new ArrayList<>();
        for (String token : targetsRaw.split(",")) {
            String t = token.trim().toUpperCase(Locale.ROOT);
            if ("ALL".equals(t)) return allDashboardRoles;
            try {
                parsed.add(UserRole.valueOf(t));
            } catch (IllegalArgumentException ignored) {}
        }
        return parsed.isEmpty() ? allDashboardRoles : parsed;
    }

    private Map<String, Object> toPostMap(CastingPost p, CastingCompany company) {
        String mediaUrl = isNotBlank(p.getMediaFileName()) ? p.getMediaFileName().trim() : null;
        String bgUrl = isNotBlank(p.getBackgroundImageFileName()) ? p.getBackgroundImageFileName().trim() : null;
        double avgRating = p.getRatingCount() > 0
                ? Math.round((p.getRatingSum() * 10.0) / p.getRatingCount()) / 10.0
                : 0.0;
        boolean isVid = isNotBlank(mediaUrl) && ("VIDEO".equalsIgnoreCase(p.getPostType())
                || mediaUrl.toLowerCase(Locale.ROOT).matches(".*\\.(mp4|webm|mov|ogg|m4v)(\\?.*)?$")
                || mediaUrl.toLowerCase(Locale.ROOT).contains("youtube")
                || mediaUrl.toLowerCase(Locale.ROOT).contains("youtu.be")
                || mediaUrl.toLowerCase(Locale.ROOT).contains("vimeo"));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("sourceType", "CASTING");
        m.put("castingCompanyId", p.getCastingCompanyId());
        m.put("companyName", company != null ? company.getCompanyName() : "Casting Studio");
        m.put("organizerName", company != null ? company.getCompanyName() : "Casting Studio");
        m.put("companyLogoPath", company != null ? company.getCompanyLogoPath() : null);
        m.put("organizationType", company != null ? company.getOrganizationType() : null);
        m.put("verifiedBadge", company != null && company.isVerifiedBadge());
        m.put("projectId", p.getProjectId());
        m.put("projectTitle", p.getProjectTitle());
        m.put("title", p.getTitle());
        m.put("description", p.getDescription());
        m.put("postType", p.getPostType());
        m.put("category", p.getCategory() != null ? p.getCategory() : "CASTING_CALL");
        m.put("isMoviePoster", isMoviePosterPost(p));
        m.put("maxPostersPerMovie", MAX_POSTERS_PER_MOVIE);
        m.put("targetDashboards", p.getTargetDashboards() != null ? p.getTargetDashboards() : "ALL");
        m.put("city", p.getCity());
        m.put("talentSought", p.getTalentSought());
        m.put("postDate", p.getPostDate() != null ? p.getPostDate().toString() : null);
        m.put("eventDate", p.getPostDate() != null ? p.getPostDate().toString() : null);
        m.put("ctaLabel", p.getCtaLabel());
        m.put("ctaLink", p.getCtaLink());
        m.put("tags", p.getTags());
        m.put("pinned", p.isPinned());
        m.put("broadcasted", p.isBroadcasted());
        m.put("notifiedCount", p.getNotifiedCount());
        m.put("mediaUrl", mediaUrl);
        m.put("backgroundImageUrl", bgUrl);
        m.put("ratingCount", p.getRatingCount());
        m.put("avgRating", avgRating);
        m.put("viewsCount", p.getViewsCount());
        m.put("isVideo", isVid);
        m.put("likesCount", p.getLikesCount());
        m.put("commentsLog", p.getCommentsLog());
        List<String> comments = isNotBlank(p.getCommentsLog())
                ? Arrays.stream(p.getCommentsLog().split("\\r?\\n")).filter(CastingPostService::isNotBlank).toList()
                : List.of();
        m.put("comments", comments);
        m.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : null);
        return m;
    }

    private static boolean isNotBlank(String s) {
        return s != null && !s.isBlank();
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private static String trimOrNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private static String strOrDefault(Object o, String def) {
        String s = str(o).trim();
        return s.isEmpty() ? def : s;
    }

    private static boolean toBool(Object o, boolean def) {
        if (o == null) return def;
        if (o instanceof Boolean b) return b;
        return Boolean.parseBoolean(String.valueOf(o));
    }

    private static Long parseLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.longValue();
        try {
            String s = String.valueOf(o).trim();
            return s.isEmpty() ? null : Long.parseLong(s);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static LocalDate parseDate(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o).trim();
        if (s.isEmpty()) return null;
        return LocalDate.parse(s);
    }
}
