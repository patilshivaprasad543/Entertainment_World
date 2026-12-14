package com.example.demo.service;

import com.example.demo.model.CastingCompanyReview;
import com.example.demo.repository.CastingCompanyReviewRepository;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.CastingCompanyRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CastingCompanyReviewService {

    private final CastingCompanyReviewRepository reviewRepo;
    private final CastingCompanyRepository companyRepo;

    public CastingCompanyReviewService(CastingCompanyReviewRepository reviewRepo,
                                       CastingCompanyRepository companyRepo) {
        this.reviewRepo = reviewRepo;
        this.companyRepo = companyRepo;
    }

    public Map<String, Object> getPublicWebsiteReviews(String query) {
        Map<Long, CastingCompany> approvedMap = companyRepo.findAll().stream()
                .filter(c -> "Approved".equalsIgnoreCase(c.getAccountStatus())
                        && !"Suspended".equalsIgnoreCase(c.getAccountSuspension()))
                .collect(Collectors.toMap(CastingCompany::getId, c -> c));

        List<CastingCompanyReview> allPublished = reviewRepo.findByPublishedTrueOrderByFeaturedDescIdDesc().stream()
                .filter(r -> approvedMap.containsKey(r.getCastingCompanyId()))
                .toList();

        String qLower = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Map<String, Object>> filtered = allPublished.stream()
                .filter(r -> {
                    if (qLower.isEmpty()) return true;
                    CastingCompany c = approvedMap.get(r.getCastingCompanyId());
                    String hay = String.join(" ",
                            c != null ? str(c.getCompanyName()) : "",
                            c != null ? str(c.getCity()) : "",
                            c != null ? str(c.getOrganizationType()) : "",
                            str(r.getAuthorName()),
                            str(r.getHighlightCategory()),
                            str(r.getHeadline()),
                            str(r.getReviewText())
                    ).toLowerCase(Locale.ROOT);
                    return hay.contains(qLower);
                })
                .map(r -> toReviewMap(r, approvedMap.get(r.getCastingCompanyId())))
                .toList();

        double avg = allPublished.stream().mapToInt(CastingCompanyReview::getRating).average().orElse(0.0);
        long studioCount = allPublished.stream().map(CastingCompanyReview::getCastingCompanyId).distinct().count();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalReviews", allPublished.size());
        out.put("overallAverageRating", Math.round(avg * 10.0) / 10.0);
        out.put("reviewedStudiosCount", studioCount);
        out.put("reviews", filtered);
        return out;
    }

    public Map<String, Object> getStudioWebsiteReviewWorkspace(CastingCompany company) {
        List<CastingCompanyReview> myReviews = reviewRepo.findByCastingCompanyIdOrderByIdDesc(company.getId());
        Map<String, Object> publicSummary = getPublicWebsiteReviews(null);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("companyId", company.getId());
        out.put("companyName", company.getCompanyName());
        out.put("representativeName", company.getRepresentativeName());
        out.put("city", company.getCity());
        out.put("organizationType", company.getOrganizationType());
        out.put("verifiedBadge", company.isVerifiedBadge());
        out.put("companyLogoPath", company.getCompanyLogoPath());
        out.put("landingPageUrl", "/dashboards/casting.html#casting-company-reviews");
        out.put("myReviewsCount", myReviews.size());
        out.put("myPublishedCount", myReviews.stream().filter(CastingCompanyReview::isPublished).count());
        out.put("totalPublicReviews", publicSummary.get("totalReviews"));
        out.put("overallAverageRating", publicSummary.get("overallAverageRating"));
        out.put("reviewedStudiosCount", publicSummary.get("reviewedStudiosCount"));
        out.put("myReviews", myReviews.stream().map(r -> toReviewMap(r, company)).toList());
        out.put("publicReviews", publicSummary.get("reviews"));
        return out;
    }

    @Transactional
    public Map<String, Object> createWebsiteReview(CastingCompany company, Map<String, Object> body) {
        CastingCompanyReview r = new CastingCompanyReview();
        r.setCastingCompanyId(company.getId());
        applyReviewFields(company, r, body);
        r.setCreatedAt(LocalDateTime.now());
        r.setUpdatedAt(LocalDateTime.now());
        return toReviewMap(reviewRepo.save(r), company);
    }

    @Transactional
    public Map<String, Object> updateWebsiteReview(CastingCompany company, Long id, Map<String, Object> body) {
        CastingCompanyReview r = reviewRepo.findByIdAndCastingCompanyId(id, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found."));
        applyReviewFields(company, r, body);
        r.setUpdatedAt(LocalDateTime.now());
        return toReviewMap(reviewRepo.save(r), company);
    }

    @Transactional
    public Map<String, Object> togglePublished(CastingCompany company, Long id) {
        CastingCompanyReview r = reviewRepo.findByIdAndCastingCompanyId(id, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found."));
        r.setPublished(!r.isPublished());
        r.setUpdatedAt(LocalDateTime.now());
        return toReviewMap(reviewRepo.save(r), company);
    }

    @Transactional
    public void deleteWebsiteReview(CastingCompany company, Long id) {
        CastingCompanyReview r = reviewRepo.findByIdAndCastingCompanyId(id, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found."));
        reviewRepo.delete(r);
    }

    private void applyReviewFields(CastingCompany company, CastingCompanyReview r, Map<String, Object> body) {
        Integer rating = parseInt(body.get("rating"));
        if (rating == null || rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5 stars.");
        }
        String reviewText = trimOrNull(str(body.get("reviewText")));
        if (!isNotBlank(reviewText)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please write your review about the website.");
        }
        String authorName = trimOrNull(str(body.get("authorName")));
        if (!isNotBlank(authorName)) {
            authorName = trimOrNull(company.getRepresentativeName());
        }
        String highlight = trimOrNull(str(body.get("highlightCategory")));
        r.setAuthorName(authorName);
        r.setHighlightCategory(isNotBlank(highlight) ? highlight : "Overall Platform");
        r.setRating(rating);
        r.setHeadline(trimOrNull(str(body.get("headline"))));
        r.setReviewText(reviewText);
        if (body.containsKey("published")) {
            r.setPublished(toBool(body.get("published"), true));
        }
    }

    private Map<String, Object> toReviewMap(CastingCompanyReview r, CastingCompany company) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("castingCompanyId", r.getCastingCompanyId());
        m.put("companyName", company != null ? company.getCompanyName() : "Casting Studio");
        m.put("companyLogoPath", company != null ? company.getCompanyLogoPath() : null);
        m.put("organizationType", company != null ? company.getOrganizationType() : null);
        m.put("city", company != null ? company.getCity() : null);
        m.put("state", company != null ? company.getState() : null);
        m.put("verifiedBadge", company != null && company.isVerifiedBadge());
        m.put("authorName", isNotBlank(r.getAuthorName()) ? r.getAuthorName() : (company != null ? company.getRepresentativeName() : ""));
        m.put("highlightCategory", r.getHighlightCategory());
        m.put("rating", r.getRating());
        m.put("headline", r.getHeadline());
        m.put("reviewText", r.getReviewText());
        m.put("featured", r.isFeatured());
        m.put("published", r.isPublished());
        m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : null);
        return m;
    }

    private static boolean isNotBlank(String s) { return s != null && !s.isBlank(); }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
    private static String trimOrNull(String s) { return (s == null || s.isBlank()) ? null : s.trim(); }
    private static boolean toBool(Object o, boolean def) {
        if (o == null) return def;
        if (o instanceof Boolean b) return b;
        return Boolean.parseBoolean(String.valueOf(o));
    }
    private static Integer parseInt(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.intValue();
        try {
            String s = String.valueOf(o).trim();
            return s.isEmpty() ? null : Integer.parseInt(s);
        } catch (NumberFormatException ex) { return null; }
    }
}
