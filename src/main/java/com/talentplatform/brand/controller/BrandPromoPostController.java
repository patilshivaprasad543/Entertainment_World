package com.talentplatform.brand.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.BrandPromoPost;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.BrandPromoPostRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

@RestController
public class BrandPromoPostController {

    private static final Set<String> ALLOWED_STATUS = Set.of("DRAFT", "SCHEDULED", "PUBLISHED", "PAUSED", "EXPIRED");

    private final BrandPromoPostRepository repo;
    private final BrandProfileRepository brandRepo;
    private final SessionAuthService sessionAuthService;

    public BrandPromoPostController(
            BrandPromoPostRepository repo,
            BrandProfileRepository brandRepo,
            SessionAuthService sessionAuthService
    ) {
        this.repo = repo;
        this.brandRepo = brandRepo;
        this.sessionAuthService = sessionAuthService;
    }

    @GetMapping("/api/v1/brand/promo-posts")
    public List<BrandPromoPost> listMyPosts(
            @RequestParam(value = "status", required = false) String status,
            HttpServletRequest request
    ) {
        BrandProfile brand = resolveOwnedBrand(request);
        String st = status != null ? status.trim().toUpperCase(Locale.ROOT) : "";
        return repo.findByBrandIdOrderByCreatedAtDesc(brand.getId()).stream()
                .filter(p -> st.isEmpty() || "ALL".equals(st) || st.equalsIgnoreCase(p.getStatus()))
                .toList();
    }

    @PostMapping("/api/v1/brand/promo-posts")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public BrandPromoPost createPost(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        BrandProfile brand = resolveOwnedBrand(request);
        BrandPromoPost post = new BrandPromoPost();
        post.setBrandId(brand.getId());
        post.setBrandName(firstNonBlank(brand.getBrandName(), "Brand Partner"));
        post.setBrandLogoUrl(trimToNull(brand.getLogoUrl()));
        applyPayload(post, body, true);
        post.setCreatedAt(LocalDateTime.now());
        post.setUpdatedAt(LocalDateTime.now());
        return repo.save(post);
    }

    @PutMapping("/api/v1/brand/promo-posts/{id}")
    @Transactional
    public BrandPromoPost updatePost(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        BrandProfile brand = resolveOwnedBrand(request);
        BrandPromoPost post = requireOwned(id, brand.getId());
        applyPayload(post, body, false);
        post.setUpdatedAt(LocalDateTime.now());
        return repo.save(post);
    }

    @PostMapping("/api/v1/brand/promo-posts/{id}/status")
    @Transactional
    public BrandPromoPost updateStatus(@PathVariable("id") Long id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        BrandProfile brand = resolveOwnedBrand(request);
        BrandPromoPost post = requireOwned(id, brand.getId());
        String next = str(body.get("status")).toUpperCase(Locale.ROOT);
        if (!ALLOWED_STATUS.contains(next)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid status.");
        }
        post.setStatus(next);
        if ("PUBLISHED".equals(next) && post.getPublishAt() == null) {
            post.setPublishAt(LocalDateTime.now());
        }
        post.setUpdatedAt(LocalDateTime.now());
        return repo.save(post);
    }

    @PostMapping("/api/v1/brand/promo-posts/{id}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public BrandPromoPost duplicate(@PathVariable("id") Long id, HttpServletRequest request) {
        BrandProfile brand = resolveOwnedBrand(request);
        BrandPromoPost src = requireOwned(id, brand.getId());
        BrandPromoPost copy = new BrandPromoPost();
        copy.setBrandId(brand.getId());
        copy.setBrandName(src.getBrandName());
        copy.setBrandLogoUrl(src.getBrandLogoUrl());
        copy.setTitle((src.getTitle() != null ? src.getTitle() : "Promo Post") + " (Copy)");
        copy.setDescription(src.getDescription());
        copy.setCategory(src.getCategory());
        copy.setImageUrl(src.getImageUrl());
        copy.setVideoUrl(src.getVideoUrl());
        copy.setWebsiteUrl(src.getWebsiteUrl());
        copy.setCtaLabel(src.getCtaLabel());
        copy.setLocation(src.getLocation());
        copy.setStatus("DRAFT");
        copy.setCreatedAt(LocalDateTime.now());
        copy.setUpdatedAt(LocalDateTime.now());
        return repo.save(copy);
    }

    @DeleteMapping("/api/v1/brand/promo-posts/{id}")
    @Transactional
    public Map<String, Object> delete(@PathVariable("id") Long id, HttpServletRequest request) {
        BrandProfile brand = resolveOwnedBrand(request);
        BrandPromoPost post = requireOwned(id, brand.getId());
        repo.delete(post);
        return Map.of("ok", true, "deletedId", id);
    }

    // Public Promotions Feed — strictly PUBLISHED posts only
    @GetMapping("/api/public/promo-posts")
    public List<BrandPromoPost> listPublicPosts(
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "q", required = false) String q
    ) {
        String catLower = str(category).toLowerCase(Locale.ROOT);
        String qLower = str(q).toLowerCase(Locale.ROOT);
        return repo.findByStatusOrderByCreatedAtDesc("PUBLISHED").stream()
                .filter(p -> catLower.isEmpty() || "all".equals(catLower) || "all promotions".equals(catLower)
                        || str(p.getCategory()).toLowerCase(Locale.ROOT).contains(catLower))
                .filter(p -> qLower.isEmpty()
                        || str(p.getTitle()).toLowerCase(Locale.ROOT).contains(qLower)
                        || str(p.getBrandName()).toLowerCase(Locale.ROOT).contains(qLower)
                        || str(p.getDescription()).toLowerCase(Locale.ROOT).contains(qLower))
                .toList();
    }

    private void applyPayload(BrandPromoPost p, Map<String, Object> body, boolean isCreate) {
        String title = str(body.get("title"));
        if (title.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Post title is required.");
        p.setTitle(title);
        p.setDescription(trimToNull(str(body.get("description"))));
        p.setCategory(firstNonBlank(str(body.get("category")), "Products"));
        p.setImageUrl(trimToNull(str(body.get("imageUrl"))));
        p.setVideoUrl(trimToNull(str(body.get("videoUrl"))));
        p.setWebsiteUrl(trimToNull(str(body.get("websiteUrl"))));
        p.setCtaLabel(firstNonBlank(str(body.get("ctaLabel")), "Learn More"));
        p.setLocation(trimToNull(str(body.get("location"))));
        String status = str(body.get("status")).toUpperCase(Locale.ROOT);
        if (status.isEmpty()) status = isCreate ? "DRAFT" : firstNonBlank(p.getStatus(), "DRAFT");
        if (!ALLOWED_STATUS.contains(status)) status = "DRAFT";
        p.setStatus(status);
        if ("PUBLISHED".equals(status) && p.getPublishAt() == null) p.setPublishAt(LocalDateTime.now());
    }

    private BrandProfile resolveOwnedBrand(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.BRAND);
        return brandRepo.findByAccountEmailIgnoreCase(user.getEmail())
                .orElseGet(() -> {
                    BrandProfile bp = new BrandProfile();
                    bp.setAccountEmail(user.getEmail());
                    bp.setBrandName(firstNonBlank(user.getOrganizationName(), user.getFullName(), "Brand Partner"));
                    return brandRepo.save(bp);
                });
    }

    private BrandPromoPost requireOwned(Long id, Long brandId) {
        BrandPromoPost p = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found."));
        if (!Objects.equals(p.getBrandId(), brandId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return p;
    }

    private static String str(Object v) { return v == null ? "" : String.valueOf(v).trim(); }
    private static String trimToNull(String v) { return v == null || v.isBlank() ? null : v.trim(); }
    private static String firstNonBlank(String... vals) {
        for (String v : vals) if (v != null && !v.isBlank()) return v.trim();
        return "";
    }
}
